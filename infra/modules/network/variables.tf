variable "name" {
  description = "Prefix for VPC resources."
  type        = string
}

variable "vpc_cidr" {
  description = "VPC CIDR block."
  type        = string
  default     = "10.20.0.0/16"
}

variable "availability_zone_count" {
  description = "Number of private subnets / AZs (minimum 2 for RDS)."
  type        = number
  default     = 2

  validation {
    condition     = var.availability_zone_count >= 2
    error_message = "At least two AZs are required."
  }
}

variable "tags" {
  description = "Additional tags."
  type        = map(string)
  default     = {}
}
