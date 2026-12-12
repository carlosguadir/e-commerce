variable "project" {
  type = string
}

variable "environment" {
  type = string
}

variable "github_repository" {
  description = "org/repository allowed to assume the deploy role."
  type        = string
}

variable "allowed_subjects" {
  description = "Exact OIDC subject claims allowed (repo/env/ref)."
  type        = list(string)
  default     = []
}

variable "create_oidc_provider" {
  description = "Create the GitHub OIDC provider. Set false if it already exists in the account."
  type        = bool
  default     = true
}

variable "oidc_provider_arn" {
  description = "Existing provider ARN when create_oidc_provider is false."
  type        = string
  default     = ""
}

variable "oidc_thumbprints" {
  description = "GitHub OIDC thumbprints."
  type        = list(string)
  default = [
    "6938fd4d98bab03faadb97b34396831e3780aea1",
    "1c58a3a8518e8759bf075b76b750d4f2df264fcd",
  ]
}

variable "state_bucket_name" {
  type = string
}

variable "state_key_prefix" {
  type = string
}

variable "database_secret_arn" {
  type = string
}

variable "tags" {
  type    = map(string)
  default = {}
}
