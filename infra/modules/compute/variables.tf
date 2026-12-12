variable "name" {
  description = "Lambda/API name prefix."
  type        = string
}

variable "image_uri" {
  description = "ECR image URI for the Spring Boot Lambda (tag included)."
  type        = string
}

variable "environment" {
  description = "Lambda environment variables."
  type        = map(string)
  sensitive   = true
}

variable "memory_size" {
  description = "Lambda memory in MB."
  type        = number
  default     = 1024
}

variable "timeout" {
  description = "Lambda timeout in seconds (API Gateway limit is 29s)."
  type        = number
  default     = 29
}

variable "reserved_concurrency" {
  description = "Reserved concurrency; -1 leaves it unreserved."
  type        = number
  default     = -1
}

variable "subnet_ids" {
  description = "Private subnet IDs."
  type        = list(string)
}

variable "security_group_ids" {
  description = "Lambda security group IDs."
  type        = list(string)
}

variable "secret_arns" {
  description = "Secrets the Lambda may read at runtime."
  type        = list(string)
  default     = []
}

variable "log_retention_days" {
  description = "CloudWatch retention for Lambda/API logs."
  type        = number
  default     = 30
}

variable "tags" {
  description = "Additional tags."
  type        = map(string)
  default     = {}
}
