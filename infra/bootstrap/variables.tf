variable "project" {
  description = "Project slug used in resource names."
  type        = string
  default     = "blossom-shop"
}

variable "aws_region" {
  description = "Region for the Terraform state bucket."
  type        = string
  default     = "us-east-1"
}

variable "state_bucket_name" {
  description = "Globally unique S3 bucket name for Terraform state."
  type        = string
}
