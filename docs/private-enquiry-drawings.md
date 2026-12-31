# Private enquiry drawing storage

FabriTrack stores customer enquiry drawings in the existing private S3 document bucket. The application does not return object keys or public object URLs. It issues short-lived presigned URLs only after checking the signed-in customer/enquiry relationship or an authenticated admin session.

## Required application environment

Set these values in the deployment environment (never commit credentials):

- `FABRITRACK_S3_ENABLED=true`
- `FABRITRACK_DOCUMENTS_BUCKET=<private-bucket-name>`
- `AWS_REGION=<bucket-region>`
- Configure the deployment's AWS credentials using the platform's secret manager / IAM role.

The bucket must have Block Public Access enabled. Do not add public-read ACLs or a public bucket policy.

## IAM permissions

Grant the application role only the required bucket/object actions, scoped to the bucket and object prefix:

- `s3:PutObject` for `customers/*/enquiries/*` and `verified/customers/*/enquiries/*`
- `s3:GetObject` for `customers/*/enquiries/*` and `verified/customers/*/enquiries/*`
- `s3:DeleteObject` for `customers/*/enquiries/*` (used to remove the temporary upload after verification)

The role does not need `s3:ListBucket` for this workflow.

## Bucket CORS

Add the exact deployed FabriTrack origin (and a separate staging origin if needed). Example; replace the origin with the real hostname:

```json
[
  {
    "AllowedOrigins": ["https://YOUR-FABRITRACK-HOST"],
    "AllowedMethods": ["PUT", "GET", "HEAD"],
    "AllowedHeaders": ["content-type"],
    "ExposeHeaders": ["ETag"],
    "MaxAgeSeconds": 300
  }
]
```

Do not use wildcard origins for the production bucket.

## Upload and access rules

- PDF, PNG and JPEG only; maximum 10 MiB per file.
- The application creates random object keys and a pending metadata record.
- The browser uploads using a five-minute presigned PUT URL and the exact signed Content-Type.
- The completion endpoint checks S3 object size, Content-Type and file signature before promoting it to a new server-generated `verified/` object key.
- The original presigned upload URL can remain valid until its five-minute expiry. Promotion plus deletion of the temporary object ensures a replayed upload URL cannot overwrite the verified object.
- Customers can list/download only verified documents belonging to their own customer account and enquiry.
- Admins can list/download verified drawings for an enquiry through admin-protected API routes.
- Vendor access is intentionally not enabled until a secure vendor identity and enquiry assignment model exists.

## Staging checklist

1. Confirm the bucket is private and public access is blocked.
2. Configure the environment variables and IAM role.
3. Apply bucket CORS for the exact staging origin.
4. Sign in as customer A, upload a PDF/PNG/JPEG and confirm it appears after verification.
5. Confirm customer B cannot list or download customer A's drawing, including by changing enquiry/document IDs.
6. Sign in as admin and confirm the drawing can be downloaded from the enquiry review panel.
7. Try a disallowed file type and a file over 10 MiB; both must be rejected.
8. Confirm no public object URL or object key is exposed in API responses.
