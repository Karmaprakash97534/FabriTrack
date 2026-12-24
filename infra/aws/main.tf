locals {
  name_prefix = "${var.project_name}-${var.environment}"
  common_tags = {
    Project     = var.project_name
    Environment = var.environment
    ManagedBy   = "Terraform"
  }
}

resource "aws_s3_bucket" "documents" {
  bucket = var.documents_bucket_name
  tags   = local.common_tags
}

resource "aws_s3_bucket_cors_configuration" "documents" {
  bucket = aws_s3_bucket.documents.id
  cors_rule {
    allowed_methods = ["GET", "HEAD", "PUT"]
    allowed_origins = var.documents_cors_allowed_origins
    allowed_headers = ["*"]
    expose_headers  = ["ETag"]
    max_age_seconds = 3000
  }
}

resource "aws_s3_bucket_public_access_block" "documents" {
  bucket                  = aws_s3_bucket.documents.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_ownership_controls" "documents" {
  bucket = aws_s3_bucket.documents.id
  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "documents" {
  bucket = aws_s3_bucket.documents.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
    bucket_key_enabled = true
  }
}

resource "aws_s3_bucket_versioning" "documents" {
  bucket = aws_s3_bucket.documents.id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "documents" {
  bucket = aws_s3_bucket.documents.id
  rule {
    id     = "expire-noncurrent-versions"
    status = "Enabled"
    noncurrent_version_expiration {
      noncurrent_days = 90
    }
  }
}

data "aws_iam_policy_document" "documents_transport" {
  statement {
    sid     = "DenyInsecureTransport"
    effect  = "Deny"
    actions = ["s3:*"]
    resources = [
      aws_s3_bucket.documents.arn,
      "${aws_s3_bucket.documents.arn}/*"
    ]
    principals {
      type        = "*"
      identifiers = ["*"]
    }
    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "documents_transport" {
  bucket = aws_s3_bucket.documents.id
  policy = data.aws_iam_policy_document.documents_transport.json
}

resource "aws_sqs_queue" "notifications_dlq" {
  name                      = "${local.name_prefix}-notifications-dlq"
  message_retention_seconds = 1209600
  sqs_managed_sse_enabled   = true
  tags                      = local.common_tags
}

resource "aws_sqs_queue" "notifications" {
  name                       = "${local.name_prefix}-notifications"
  visibility_timeout_seconds = 60
  message_retention_seconds  = 345600
  receive_wait_time_seconds  = 20
  sqs_managed_sse_enabled    = true
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.notifications_dlq.arn
    maxReceiveCount     = 5
  })
  tags = local.common_tags
}


# Customer document malware scanning has its own queue and DLQ.
# This is intentionally separate from notification processing.
resource "aws_sqs_queue" "document_scan_dlq" {
  name                      = "${local.name_prefix}-document-scan-dlq"
  message_retention_seconds = 1209600
  sqs_managed_sse_enabled   = true
  tags                      = local.common_tags
}

resource "aws_sqs_queue" "document_scan" {
  name                       = "${local.name_prefix}-document-scan"
  visibility_timeout_seconds = 300
  message_retention_seconds  = 345600
  receive_wait_time_seconds  = 20
  sqs_managed_sse_enabled    = true
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.document_scan_dlq.arn
    maxReceiveCount     = 5
  })
  tags = local.common_tags
}

resource "aws_ses_domain_identity" "sender" {
  count  = var.ses_domain == "" ? 0 : 1
  domain = var.ses_domain
}

resource "aws_ses_domain_dkim" "sender" {
  count  = var.ses_domain == "" ? 0 : 1
  domain = aws_ses_domain_identity.sender[0].domain
}


# The API producer can enqueue scan requests but cannot consume them.
data "aws_iam_policy_document" "document_scan_producer" {
  statement {
    sid       = "EnqueueDocumentScans"
    effect    = "Allow"
    actions   = ["sqs:SendMessage"]
    resources = [aws_sqs_queue.document_scan.arn]
  }
}

resource "aws_iam_policy" "document_scan_producer" {
  name        = "${local.name_prefix}-document-scan-producer"
  description = "Send-only permission for the FabriTrack document scan queue."
  policy      = data.aws_iam_policy_document.document_scan_producer.json
  tags        = local.common_tags
}

# Scanner worker is read-only on S3 and cannot delete or overwrite source objects.
data "aws_iam_policy_document" "document_scan_worker" {
  statement {
    sid    = "ConsumeDocumentScanJobs"
    effect = "Allow"
    actions = [
      "sqs:ReceiveMessage",
      "sqs:DeleteMessage",
      "sqs:ChangeMessageVisibility",
      "sqs:GetQueueAttributes"
    ]
    # The worker consumes only the active scan queue. DLQ inspection/redrive
    # belongs to a separately authorized operator role.
    resources = [aws_sqs_queue.document_scan.arn]
  }

  statement {
    sid       = "ReadExactDocumentVersions"
    effect    = "Allow"
    actions   = ["s3:GetObjectVersion"]
    resources = ["${aws_s3_bucket.documents.arn}/*"]
  }
}

resource "aws_iam_policy" "document_scan_worker" {
  name        = "${local.name_prefix}-document-scan-worker"
  description = "Read-only S3 and queue-consumer permissions for the malware scanner."
  policy      = data.aws_iam_policy_document.document_scan_worker.json
  tags        = local.common_tags
}

data "aws_iam_policy_document" "runtime" {
  statement {
    sid       = "ListPrivateDocuments"
    effect    = "Allow"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.documents.arn]
  }

  statement {
    sid       = "ReadWritePrivateDocuments"
    effect    = "Allow"
    actions   = ["s3:GetObject", "s3:PutObject"]
    resources = ["${aws_s3_bucket.documents.arn}/*"]
  }

  statement {
    sid    = "ProcessNotificationJobs"
    effect = "Allow"
    actions = [
      "sqs:SendMessage",
      "sqs:ReceiveMessage",
      "sqs:DeleteMessage",
      "sqs:ChangeMessageVisibility",
      "sqs:GetQueueAttributes"
    ]
    resources = [
      aws_sqs_queue.notifications.arn,
      aws_sqs_queue.notifications_dlq.arn
    ]
  }

  dynamic "statement" {
    for_each = var.ses_domain == "" ? [] : [1]
    content {
      sid       = "SendFabriTrackEmails"
      effect    = "Allow"
      actions   = ["ses:SendEmail", "ses:SendRawEmail"]
      resources = [aws_ses_domain_identity.sender[0].arn]
    }
  }
}

resource "aws_iam_policy" "runtime" {
  name        = "${local.name_prefix}-runtime"
  description = "Least-privilege access for FabriTrack document and notification integrations."
  policy      = data.aws_iam_policy_document.runtime.json
  tags        = local.common_tags
}
