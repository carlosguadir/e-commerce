variable "name" {
  description = "RDS identifier and resource prefix."
  type        = string
}

variable "db_name" {
  description = "Initial PostgreSQL database."
  type        = string
  default     = "blossom"
}

variable "username" {
  description = "Master username; the password is managed by RDS in Secrets Manager."
  type        = string
  default     = "blossom"
}

variable "instance_class" {
  description = "RDS instance class."
  type        = string
  default     = "db.t4g.micro"
}

variable "engine_version" {
  description = "PostgreSQL major version."
  type        = string
  default     = "16"
}

variable "allocated_storage" {
  description = "Initial storage in GiB."
  type        = number
  default     = 20
}

variable "max_allocated_storage" {
  description = "Storage autoscaling ceiling in GiB."
  type        = number
  default     = 100
}

variable "multi_az" {
  description = "Enable Multi-AZ."
  type        = bool
  default     = false
}

variable "backup_retention_period" {
  description = "Automated backup retention in days."
  type        = number
  default     = 7
}

variable "deletion_protection" {
  description = "Protect the database from deletion."
  type        = bool
  default     = false
}

variable "skip_final_snapshot" {
  description = "Skip the final snapshot when the database is destroyed."
  type        = bool
  default     = true
}

variable "performance_insights_enabled" {
  description = "Enable Performance Insights."
  type        = bool
  default     = false
}

variable "subnet_ids" {
  description = "Private subnet IDs for RDS."
  type        = list(string)
}

variable "security_group_ids" {
  description = "Security groups attached to RDS and RDS Proxy."
  type        = list(string)
}

variable "use_proxy" {
  description = "Create an RDS Proxy (recommended for Prod)."
  type        = bool
  default     = false
}

variable "tags" {
  description = "Additional tags."
  type        = map(string)
  default     = {}
}
