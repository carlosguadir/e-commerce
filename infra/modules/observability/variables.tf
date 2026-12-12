variable "name" {
  description = "Alarm/topic name prefix."
  type        = string
}

variable "lambda_function_name" {
  description = "Lambda function name."
  type        = string
}

variable "api_id" {
  description = "API Gateway HTTP API id."
  type        = string
}

variable "api_stage" {
  description = "API Gateway stage."
  type        = string
  default     = "$default"
}

variable "db_instance_identifier" {
  description = "RDS instance identifier."
  type        = string
}

variable "alarm_email" {
  description = "Optional email subscribed to the alarm topic."
  type        = string
  default     = ""
}

variable "alarm_actions" {
  description = "Additional alarm action ARNs."
  type        = list(string)
  default     = []
}

variable "lambda_duration_threshold_ms" {
  description = "P95 Lambda duration alarm threshold."
  type        = number
  default     = 5000
}

variable "db_connections_threshold" {
  description = "Database connection alarm threshold."
  type        = number
  default     = 50
}

variable "tags" {
  description = "Additional tags."
  type        = map(string)
  default     = {}
}
