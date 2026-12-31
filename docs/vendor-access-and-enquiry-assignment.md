# Vendor accounts and enquiry assignment

## Account lifecycle
1. A workshop submits the existing partner registration form. New suppliers remain PENDING and inactive.
2. An administrator verifies the supplier. Only VERIFIED + active suppliers can be assigned.
3. An administrator assigns the supplier to a specific enquiry.
4. From that assignment row, the administrator creates a 24-hour, single-use activation invitation.
5. The raw invitation token is returned once to the authenticated administrator. Only its SHA-256 hash and expiry are stored.
6. The vendor opens the private invitation link and sets a password (10-72 UTF-8 bytes). Passwords are BCrypt encoded.
7. Vendor login creates a session with a rotated session ID. Logout invalidates the session.

The invitation link must be sent privately to the intended vendor. Email delivery is not automated in this release; do not paste the link into public channels. Issuing an invitation to an already-activated account is rejected.

## Access boundaries
- Vendor endpoints require the vendor ID in the server-side session and an active VERIFIED supplier record.
- Vendors can list only enquiries with an active ASSIGNED row for their supplier ID.
- Drawing list/download routes re-check the assignment on every request and return only verified documents.
- Revoking an assignment immediately prevents subsequent vendor API access to that enquiry.
- Vendor enquiry summaries expose only the technical fields needed to assess the work; customer names, phone numbers, email addresses, and free-text notes are excluded.
- Admin assignment and invitation routes remain protected by the existing /api/** administrator rule.
- Customer and vendor APIs use the existing CSRF cookie/header flow.

## Important deployment and security follow-up
- Configure a production HTTPS origin and secure session-cookie settings before external vendor onboarding.
- Add edge/application rate limiting and monitoring for vendor login and invitation acceptance before broad production rollout.
- Set up email delivery with verified recipient and invitation URL construction before automating invitations.
- Review retention and data-minimisation rules for free-text enquiry notes; do not put customer contact details in technical notes shared with vendors.
- Test assignment isolation, revocation, session expiry, CSRF, and private S3 download behaviour in staging.
- Vendor drawing endpoints require the existing private S3 feature to be enabled; assigned enquiry listing and account access do not.
- The current vendor workspace is a minimal secure workflow; it does not yet support vendor quotation submission or self-service company-profile editing.


## Vendor self-service quotation submission

- A signed-in vendor can submit a quotation only for an enquiry currently assigned to that vendor.
- The supplier identity comes from the server-side vendor session; the request cannot choose a supplier or customer ID.
- Customer identity is derived from the assigned enquiry. Enquiries without a registered customer account are not eligible for customer-visible quotations.
- Quantity, rate, lead time and validity are validated server-side. The total is calculated by the server.
- New submissions are saved as DRAFT and are not visible to the customer until an administrator reviews and changes the quotation status to SENT.
- The response contains only the submission reference and commercial summary, not customer contact details.
- Duplicate active submissions for the same vendor/enquiry are rejected. This is an application-level guard; production concurrency hardening should add a database uniqueness strategy or transactional locking.
- Vendor UI includes a quotation form on each assigned enquiry. After successful submission, the form is disabled to prevent accidental resubmission.
- Before release, test the full customer visibility transition in staging and confirm that admin review/edit flows continue to work.
