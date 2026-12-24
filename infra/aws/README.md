# FabriTrack AWS foundation (Terraform)

This is infrastructure-as-code only. It does **not** create AWS resources until an operator runs Terraform with an authorized AWS account and explicitly approves the plan.

## Product-aligned resources

- **Amazon S3**: private bucket for future fabrication drawings, project documents and stored quotation artifacts. Public access is blocked, bucket-owner enforcement is enabled, server-side encryption is enabled, versioning is enabled, and insecure transport is denied.
- **Amazon SQS**: separate notification and customer-document scan queues, each with long polling, server-side encryption and a dead-letter queue after five failed receives. Scan producer and worker IAM policies are separate; the scanner worker receives read-only S3 access.
- **Amazon SES**: optional domain identity and DKIM tokens when `ses_domain` is supplied. The domain remains unverified until the returned DNS records are published and verification completes.
- **AWS IAM**: least-privilege policies for the application runtime, scan-job producer, and scanner worker. The worker can read source objects and consume scan messages, but cannot overwrite or delete S3 objects. Attach policies to dedicated roles; do not put access keys in application properties or source control.

## Not included yet

The running application remains hosted on Render. This foundation does not migrate hosting or PostgreSQL to AWS, and it does not yet connect application code to S3, SQS or SES. The scan queue is infrastructure-only until a transactional outbox producer and idempotent scanner worker are implemented and tested. Those require a separate tested application integration and production configuration. RDS, CloudWatch alarms, WAF and CloudFront should be evaluated in later stages after cost and architecture review.

## Prerequisites

- Terraform >= 1.5
- AWS CLI credentials for a dedicated non-production AWS account/role
- A globally unique S3 bucket name
- Optional: a domain you control for SES verification

## Plan before apply

From this directory:

```bash
terraform init
terraform fmt -check
terraform validate
terraform plan -var='documents_bucket_name=YOUR-GLOBALLY-UNIQUE-BUCKET' -var='environment=dev'
```

Review the plan, region, account ID, bucket name, and expected costs. Do not run `terraform apply` until the account owner has approved the exact plan. Keep Terraform state in a private, encrypted backend with restricted access; never commit state files.

## Outputs to configure later

- `documents_bucket_name`: S3 bucket name for the application storage adapter.
- `notifications_queue_url`: SQS URL for the notification producer/consumer.
- `runtime_policy_arn`: attach to the application runtime role.
- `ses_dkim_tokens`: publish as DNS CNAME records if SES is enabled.

Before production use, implement and test customer ownership checks, file type/size limits, malware scanning, a transactional outbox, idempotent SQS consumption, scan-state locking, signed URL expiry, SES bounce/complaint handling, secret redaction, backups and monitoring. Do not grant the scan worker S3 write/delete permissions unless a separately reviewed quarantine workflow requires them.
