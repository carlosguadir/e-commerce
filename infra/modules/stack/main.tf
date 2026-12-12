locals {
  prefix = "${var.project}-${var.environment}"
}

module "network" {
  source = "../network"

  name                    = local.prefix
  vpc_cidr                = var.vpc_cidr
  availability_zone_count = var.availability_zone_count
  tags                    = var.tags
}

module "ecr" {
  source = "../ecr"

  name = local.prefix
  tags = var.tags
}

module "database" {
  source = "../database"

  name                         = local.prefix
  instance_class               = var.db_instance_class
  allocated_storage            = var.db_allocated_storage
  max_allocated_storage        = var.db_max_allocated_storage
  multi_az                     = var.db_multi_az
  backup_retention_period      = var.db_backup_retention_period
  deletion_protection          = var.db_deletion_protection
  skip_final_snapshot          = var.db_skip_final_snapshot
  performance_insights_enabled = var.db_performance_insights_enabled
  use_proxy                    = var.db_use_proxy
  subnet_ids                   = module.network.private_subnet_ids
  security_group_ids           = [module.network.database_security_group_id]
  tags                         = var.tags
}

data "aws_secretsmanager_secret_version" "database" {
  secret_id = module.database.master_user_secret_arn

  depends_on = [module.database]
}

locals {
  db_credentials = jsondecode(data.aws_secretsmanager_secret_version.database.secret_string)
}

module "compute" {
  source = "../compute"

  name                 = local.prefix
  image_uri            = var.lambda_image_uri
  memory_size          = var.lambda_memory_size
  timeout              = var.lambda_timeout
  reserved_concurrency = var.lambda_reserved_concurrency
  subnet_ids           = module.network.private_subnet_ids
  security_group_ids   = [module.network.lambda_security_group_id]
  secret_arns          = [module.database.master_user_secret_arn]
  log_retention_days   = var.log_retention_days
  tags                 = var.tags

  environment = {
    SPRING_PROFILES_ACTIVE                     = var.environment == "prod" ? "prod" : "qa"
    DB_URL                                     = "jdbc:postgresql://${module.database.host}:${module.database.port}/${module.database.db_name}?sslmode=require"
    DB_USER                                    = tostring(local.db_credentials["username"])
    DB_PASSWORD                                = tostring(local.db_credentials["password"])
    SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE = "2"
    SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE      = "1"
    APP_CURRENCY                               = var.app_currency
    APP_VERSION                                = var.app_version
    JWT_ISSUER                                 = var.jwt_issuer
    JWT_AUDIENCE                               = var.jwt_audience
    JWT_KEY_ID                                 = var.jwt_key_id
    JWT_PRIVATE_KEY_PEM                        = var.jwt_private_key_pem
    JWT_PUBLIC_KEY_PEM                         = var.jwt_public_key_pem
    JWT_PREVIOUS_PUBLIC_KEYS                   = var.jwt_previous_public_keys
    REFRESH_COOKIE_SECURE                      = "true"
    CORS_ALLOWED_ORIGINS                       = var.cors_allowed_origins
    REQUIRE_PRIVACY_CONSENT                    = "true"
    APP_SCHEDULING_ENABLED                     = "false"
    SERVER_FORWARD_HEADERS_STRATEGY            = "framework"
  }
}

module "edge" {
  source = "../edge"

  providers = {
    aws           = aws
    aws.us_east_1 = aws.us_east_1
  }

  name                = local.prefix
  api_domain          = module.compute.api_host
  domain_name         = var.domain_name
  acm_certificate_arn = var.acm_certificate_arn
  waf_rate_limit      = var.waf_rate_limit
  tags                = var.tags
}

module "observability" {
  source = "../observability"

  name                   = local.prefix
  lambda_function_name   = module.compute.function_name
  api_id                 = module.compute.api_id
  db_instance_identifier = module.database.instance_identifier
  alarm_email            = var.alarm_email
  alarm_actions          = var.alarm_actions
  tags                   = var.tags
}
