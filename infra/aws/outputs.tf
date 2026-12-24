output "documents_bucket_name" {
  value       = aws_s3_bucket.documents.bucket
  description = "Private S3 bucket for fabrication documents."
}

output "notifications_queue_url" {
  value       = aws_sqs_queue.notifications.url
  description = "SQS notification queue URL."
}

output "notifications_dlq_arn" {
  value       = aws_sqs_queue.notifications_dlq.arn
  description = "Dead-letter queue ARN for failed notification jobs."
}

output "runtime_policy_arn" {
  value       = aws_iam_policy.runtime.arn
  description = "Attach this policy to the approved application runtime IAM role."
}

output "ses_dkim_tokens" {
  value       = var.ses_domain == "" ? [] : aws_ses_domain_dkim.sender[0].dkim_tokens
  description = "Publish these three CNAME records in DNS to enable SES DKIM."
}

output "document_scan_queue_url" {
  value       = aws_sqs_queue.document_scan.url
  description = "Dedicated SQS queue for customer document malware scan jobs."
}

output "document_scan_dlq_arn" {
  value       = aws_sqs_queue.document_scan_dlq.arn
  description = "Dead-letter queue ARN for failed document scan jobs."
}

output "document_scan_producer_policy_arn" {
  value       = aws_iam_policy.document_scan_producer.arn
  description = "Send-only policy for the application scan-job producer."
}

output "document_scan_worker_policy_arn" {
  value       = aws_iam_policy.document_scan_worker.arn
  description = "Read-only S3 and SQS consumer policy for the scan worker."
}
