output "state_bucket_name" {
  value = aws_s3_bucket.state.bucket
}

output "state_bucket_region" {
  value = aws_s3_bucket.state.region
}
