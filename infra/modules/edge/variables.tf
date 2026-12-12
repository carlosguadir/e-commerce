variable "name" {
  description = "Resource prefix."
  type        = string
}

variable "api_domain" {
  description = "API Gateway hostname (no scheme)."
  type        = string
}

variable "domain_name" {
  description = "Optional custom domain (requires acm_certificate_arn)."
  type        = string
  default     = ""
}

variable "acm_certificate_arn" {
  description = "Optional ACM certificate ARN in us-east-1."
  type        = string
  default     = ""
}

variable "waf_rate_limit" {
  description = "Requests per 5 minutes per IP before WAF blocks."
  type        = number
  default     = 2000
}

variable "price_class" {
  description = "CloudFront price class."
  type        = string
  default     = "PriceClass_100"
}

variable "tags" {
  description = "Additional tags."
  type        = map(string)
  default     = {}
}
