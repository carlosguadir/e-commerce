variable "project" {
  type    = string
  default = "blossom-shop"
}

variable "environment" {
  type    = string
  default = "prod"
}

variable "aws_region" {
  type    = string
  default = "us-east-1"
}

variable "state_bucket_name" {
  description = "S3 bucket created by infra/bootstrap."
  type        = string
}

variable "state_key_prefix" {
  type    = string
  default = "blossom-shop/prod"
}

variable "lambda_image_uri" {
  description = "ECR image URI (repository URL + tag) built by the deployment workflow."
  type        = string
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
  default = "prod"
}

variable "domain_name" {
  type    = string
  default = ""
}

variable "acm_certificate_arn" {
  type    = string
  default = ""
}

variable "alarm_email" {
  type    = string
  default = ""
}

variable "github_repository" {
  description = "org/repository for the GitHub OIDC deploy role; empty disables it."
  type        = string
  default     = ""
}

variable "github_allowed_subjects" {
  type    = list(string)
  default = []
}

variable "create_oidc_provider" {
  type    = bool
  default = true
}

variable "oidc_provider_arn" {
  type    = string
  default = ""
}

variable "cors_allowed_origins" {
  description = "Browser origin allowed for refresh-token Origin validation."
  type        = string
  default     = ""
}
