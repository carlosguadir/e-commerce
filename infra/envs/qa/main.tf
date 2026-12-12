module "stack" {
  source = "../../modules/stack"

  providers = {
    aws           = aws
    aws.us_east_1 = aws.us_east_1
  }

  project     = var.project
  environment = var.environment
  aws_region  = var.aws_region
  tags        = local.tags

  vpc_cidr                = "10.20.0.0/16"
  availability_zone_count = 2

  db_instance_class               = "db.t4g.micro"
  db_allocated_storage            = 20
  db_max_allocated_storage        = 100
  db_multi_az                     = false
  db_backup_retention_period      = 7
  db_deletion_protection          = false
  db_skip_final_snapshot          = true
  db_performance_insights_enabled = false
  db_use_proxy                    = false

  lambda_image_uri            = var.lambda_image_uri
  lambda_memory_size          = 1024
  lambda_timeout              = 29
  lambda_reserved_concurrency = 5
  log_retention_days          = 14

  jwt_key_id               = var.jwt_key_id
  jwt_private_key_pem      = var.jwt_private_key_pem
  jwt_public_key_pem       = var.jwt_public_key_pem
  jwt_previous_public_keys = var.jwt_previous_public_keys
  app_version              = var.app_version
  app_currency             = "USD"
  cors_allowed_origins     = var.cors_allowed_origins

  domain_name         = var.domain_name
  acm_certificate_arn = var.acm_certificate_arn
  waf_rate_limit      = 1000
  alarm_email         = var.alarm_email
}

module "iam_oidc" {
  source = "../../modules/iam-oidc"
  count  = var.github_repository == "" ? 0 : 1

  providers = {
    aws = aws
  }

  project           = var.project
  environment       = var.environment
  github_repository = var.github_repository
  allowed_subjects  = var.github_allowed_subjects

  create_oidc_provider = var.create_oidc_provider
  oidc_provider_arn    = var.oidc_provider_arn

  state_bucket_name   = var.state_bucket_name
  state_key_prefix    = var.state_key_prefix
  database_secret_arn = module.stack.database_secret_arn
  tags                = local.tags

  depends_on = [module.stack]
}
