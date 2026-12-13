# AWS platform (Block B)

Terraform for the optional AWS deployment described in
[`../docs/architecture.md`](../docs/architecture.md). This code is **not applied**
and no AWS resources exist. Block B depends on the business decisions in
`plan.md` §13 (accounts, domain/TLS, budget, RPO/RTO, privacy).

## What it creates

```text
Route 53 (optional) -> CloudFront + WAF
                         ├── /*      -> private S3 bucket (SPA, OAC)
                         └── /api/*  -> API Gateway HTTP API
                                           └── Lambda (container image,
                                               Lambda Web Adapter)
                                                 ├── RDS PostgreSQL (+ Proxy in Prod)
                                                 ├── Secrets Manager VPC endpoint
                                                 └── CloudWatch logs / X-Ray / alarms
```

- VPC with two private subnets, no NAT; Lambda egress is limited to RDS,
  Secrets Manager and DNS.
- RDS PostgreSQL 16, KMS-encrypted, RDS-managed master password in Secrets
  Manager; optional RDS Proxy for Prod.
- ECR repository, Lambda container image (Java 21 + Lambda Web Adapter),
  HTTP API `$default` route, live alias.
- S3 + CloudFront + OAC, SPA routing function, CloudFront response headers
  (CSP/HSTS/X-Frame-Options/…), WAF managed rules and IP rate limit.
- CloudWatch alarms for Lambda errors/throttles/duration, API 5xx, RDS CPU and
  connections; optional SNS email subscription.
- GitHub OIDC deploy role and state bucket bootstrap.

## Repository layout

```text
infra/
├── bootstrap/            # state bucket (local state, run once with admin creds)
├── modules/
│   ├── network/          # VPC, private subnets, SGs, Secrets Manager endpoint
│   ├── database/         # RDS, KMS, secret, optional RDS Proxy
│   ├── ecr/              # image repository
│   ├── compute/          # Lambda, IAM, API Gateway, logs
│   ├── edge/             # S3, CloudFront, WAF, SPA router/headers
│   ├── observability/    # CloudWatch alarms + SNS
│   ├── iam-oidc/         # GitHub Actions OIDC role
│   └── stack/            # composition of the app infrastructure
└── envs/{qa,prod}/       # environment roots + remote backend examples
```

## Bootstrap (admin credentials)

These steps create AWS resources. Do them only after closing §13 and with an
approved account.

```bash
cd infra/bootstrap
terraform init
terraform apply -var="state_bucket_name=blossom-tfstate-<account-id>"
```

Copy the examples in `envs/<env>/`:

```bash
cd infra/envs/qa
cp backend.hcl.example backend.hcl       # edit bucket/key
cp terraform.tfvars.example terraform.tfvars
```

Put the JWT PEMs in environment variables (never in tfvars or Git):

```bash
export TF_VAR_jwt_private_key_pem="$(cat ../../../secrets/dev/jwt-private.pem)"
export TF_VAR_jwt_public_key_pem="$(cat ../../../secrets/dev/jwt-public.pem)"
```

Generate deployment keys separately from local dev keys for QA/Prod.

### First apply (admin credentials)

The GitHub deploy role cannot create itself, so the first apply is manual:

```bash
terraform init -backend-config=backend.hcl
terraform apply \
  -var="lambda_image_uri=public.ecr.aws/docker/library/amazoncorretto:21-al2023" \
  -target=module.stack.module.ecr
```

Build and push the initial image, then apply the full stack:

```bash
ECR_URL="$(terraform output -raw ecr_repository_url)"
aws ecr get-login-password --region us-east-1 \
  | podman login --username AWS --password-stdin "${ECR_URL%%/*}"
podman build -f ../../../backend/Dockerfile.lambda \
  --ignorefile ../../../backend/.dockerignore.lambda \
  -t "${ECR_URL}:bootstrap" ../../../backend
podman push "${ECR_URL}:bootstrap"

terraform apply -var="lambda_image_uri=${ECR_URL}:bootstrap"
```

The first apply also creates the GitHub OIDC provider and deploy role. After
that, set `create_oidc_provider=false` and `oidc_provider_arn=<arn>` for
subsequent applies.

## Terraform validation without AWS

```bash
terraform fmt -check -recursive infra
for env in qa prod; do
  (cd "infra/envs/${env}" && terraform init -backend=false && terraform validate)
done
```

CI runs the same checks. `terraform plan` needs AWS credentials and is not run
in the challenge environment.

## GitHub Actions deployment

`.github/workflows/deploy.yml` deploys on `main` (QA by default) or manually to
`qa`/`prod` via the GitHub environment. Configure repository variables:

| Name | Purpose |
|---|---|
| `AWS_REGION` | AWS region |
| `TF_STATE_BUCKET` | bootstrap state bucket |
| `AWS_DEPLOY_ROLE_ARN` | role ARN from the `iam-oidc` module |
| `OIDC_PROVIDER_ARN` | existing GitHub OIDC provider ARN |
| `DOMAIN_NAME`, `ACM_CERTIFICATE_ARN` | optional custom domain |
| `ALARM_EMAIL` | optional alarm email |
| `VITE_ANALYTICS_ENABLED` | optional `true` to build Mixpanel into the SPA |

Environment secrets:

- `JWT_PRIVATE_KEY_PEM`
- `JWT_PUBLIC_KEY_PEM`
- `VITE_MIXPANEL_TOKEN` (optional; required when analytics is enabled)

The workflow builds the jar/frontend, ensures the ECR repository, builds and
pushes the Lambda image with Podman, applies Terraform, then applies again with
`cors_allowed_origins` set to the CloudFront/custom domain so the refresh-token
Origin check accepts the SPA. Finally it syncs `frontend/dist` to S3,
invalidates CloudFront and smoke-tests `/api/products`.

Protect the `prod` GitHub environment with required reviewers.

## Known gaps / pending tasks

- **Secrets in Lambda environment:** the DB password (from the RDS-managed
  secret) and JWT PEMs are injected as Lambda environment variables by
  Terraform. They are encrypted at rest and never in Git, but a runtime fetch
  from Secrets Manager (Lambda extension or OIDC-authenticated app role) is the
  production hardening target.
- **Migrations:** Flyway currently runs when the Lambda container starts.
  A dedicated migrator Lambda invoked before publishing is still pending; use
  expand/contract migrations until then. QA uses the `qa` profile (seed data);
  Prod has no seed, so the first-admin creation procedure is still pending.
- **Zip/SnapStart:** this implementation deploys a container image with Lambda
  Web Adapter. Zip packaging and SnapStart remain a future optimization.
- **Direct API endpoint:** CloudFront fronts the API, but the API Gateway
  `execute-api` URL remains publicly reachable unless an origin-verify header or
  resource policy is added. Restrict it before production so WAF cannot be
  bypassed.
- **IAM breadth:** the GitHub deploy role attaches `PowerUserAccess` plus
  scoped IAM role management because Terraform manages IAM. Review and split
  plan/apply roles before a real production account.
- **Key rotation:** primary JWT PEMs can be injected as environment variables,
  but previous public keys still expect file paths. Add inline previous-key
  support or fetch the key ring from Secrets Manager before rotating keys in
  Lambda.
- **Domain/TLS, budgets, RPO/RTO, privacy and Mixpanel** are pending §13
  decisions; the stack uses the CloudFront default certificate when no domain
  is supplied.
- **Scheduled jobs:** idempotency and expired-refresh-token cleanup still use
  `@Scheduled` locally; replace them with EventBridge Scheduler when the Lambda
  compute module is deployed (see `docs/architecture.md` §2.2).
