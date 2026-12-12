output "ecr_repository_url" {
  value = module.ecr.repository_url
}

output "ecr_repository_arn" {
  value = module.ecr.repository_arn
}

output "lambda_function_name" {
  value = module.compute.function_name
}

output "lambda_function_arn" {
  value = module.compute.function_arn
}

output "lambda_role_arn" {
  value = module.compute.lambda_role_arn
}

output "api_endpoint" {
  value = module.compute.api_endpoint
}

output "cloudfront_domain_name" {
  value = module.edge.distribution_domain_name
}

output "cloudfront_distribution_id" {
  value = module.edge.distribution_id
}

output "cloudfront_distribution_arn" {
  value = module.edge.distribution_arn
}

output "web_bucket_name" {
  value = module.edge.bucket_name
}

output "web_bucket_arn" {
  value = module.edge.bucket_arn
}

output "waf_web_acl_arn" {
  value = module.edge.waf_web_acl_arn
}

output "database_instance_identifier" {
  value = module.database.instance_identifier
}

output "database_secret_arn" {
  value = module.database.master_user_secret_arn
}

output "alarm_topic_arn" {
  value = module.observability.alarm_topic_arn
}
