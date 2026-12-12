output "function_name" {
  value = aws_lambda_function.this.function_name
}

output "function_arn" {
  value = aws_lambda_function.this.arn
}

output "alias_arn" {
  value = aws_lambda_alias.live.arn
}

output "lambda_role_arn" {
  value = aws_iam_role.lambda.arn
}

output "api_id" {
  value = aws_apigatewayv2_api.this.id
}

output "api_endpoint" {
  value = aws_apigatewayv2_api.this.api_endpoint
}

output "api_host" {
  value = replace(aws_apigatewayv2_api.this.api_endpoint, "https://", "")
}

output "api_execution_arn" {
  value = aws_apigatewayv2_api.this.execution_arn
}
