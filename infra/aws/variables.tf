variable "aws_region" {
  description = "AWS region for FabriTrack resources."
  type        = string
  default     = "ap-south-1"
}

variable "project_name" {
  description = "Short project identifier used in resource names."
  type        = string
  default     = "fabritrack"
}

variable "environment" {
  description = "Environment name, such as dev, staging, or production."
  type        = string
  default     = "dev"
  validation {
    condition     = contains(["dev", "staging", "production"], var.environment)
    error_message = "environment must be dev, staging, or production."
  }
}

variable "documents_bucket_name" {
  description = "Globally unique S3 bucket name for private fabrication drawings and documents."
  type        = string
}

variable "ses_domain" {
  description = "Optional domain to verify in SES. Leave empty to skip SES identity creation."
  type        = string
  default     = ""
}

variable "documents_cors_allowed_origins" {
  description = "Browser origins allowed to use short-lived presigned S3 document URLs."
  type        = list(string)
  default = [
    "https://fabritrack-c0kv.onrender.com",
    "http://localhost:5173",
    "http://localhost:3000"
  ]
}
