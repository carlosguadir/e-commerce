variable "project" {
  type = string
}

variable "environment" {
  type = string
}

variable "aws_region" {
  type = string
}

variable "vpc_cidr" {
  type    = string
  default = "10.20.0.0/16"
}

variable "availability_zone_count" {
  type    = number
  default = 2
}

variable "db_instance_class" {
  type    = string
  default = "db.t4g.micro"
}

variable "db_allocated_storage" {
  type    = number
  default = 20
}

variable "db_max_allocated_storage" {
  type    = number
  default = 100
}

variable "db_multi_az" {
  type    = bool
  default = false
}

variable "db_backup_retention_period" {
  type    = number
  default = 7
}

variable "db_deletion_protection" {
  type    = bool
  default = false
}

variable "db_skip_final_snapshot" {
  type    = bool
  default = true
}

variable "db_performance_insights_enabled" {
  type    = bool
  default = false
}

variable "db_use_proxy" {
  type    = bool
  default = false
}

variable "lambda_image_uri" {
  description = "Spring Boot Lambda image URI including tag."
  type        = string
}

variable "lambda_memory_size" {
  type    = number
  default = 1024
}

variable "lambda_timeout" {
  type    = number
  default = 29
}

variable "lambda_reserved_concurrency" {
  type    = number
  default = -1
}

variable "log_retention_days" {
  type    = number
  default = 30
}

variable "jwt_issuer" {
  type    = string
  default = "blossom-api"
}

variable "jwt_audience" {
  type    = string
  default = "blossom-web"
}

variable "jwt_key_id" {
  type    = string
  default = "prod-1"
}

variable "jwt_private_key_pem" {
  type      = string
  sensitive = true
}

variable "jwt_public_key_pem" {
  type      = string
  sensitive = true
}

variable "jwt_previous_public_keys" {
  type    = string
  default = ""
}

variable "app_version" {
  type    = string
  default = "dev"
}

variable "app_currency" {
  type    = string
  default = "USD"
}

variable "cors_allowed_origins" {
  type    = string
  default = ""
}

variable "domain_name" {
  type    = string
  default = ""
}

variable "acm_certificate_arn" {
  type    = string
  default = ""
}

variable "waf_rate_limit" {
  type    = number
  default = 2000
}

variable "alarm_email" {
  type    = string
  default = ""
}

variable "alarm_actions" {
  type    = list(string)
  default = []
}

variable "tags" {
  type    = map(string)
  default = {}
}
