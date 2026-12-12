output "cloudfront_domain_name" {
  value = module.stack.cloudfront_domain_name
}

output "cloudfront_distribution_id" {
  value = module.stack.cloudfront_distribution_id
}

output "web_bucket_name" {
  value = module.stack.web_bucket_name
}

output "ecr_repository_url" {
  value = module.stack.ecr_repository_url
}

output "api_endpoint" {
  value = module.stack.api_endpoint
}

output "deploy_role_arn" {
  value = try(module.iam_oidc[0].deploy_role_arn, null)
}
