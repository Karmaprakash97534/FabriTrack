# FabriTrack AI Copilot — staged rollout

## Phase 1: Enquiry draft assistant (implemented foundation)

Endpoint: `POST /api/ai/enquiry-draft`

The endpoint accepts a plain-text fabrication requirement (maximum 2,000 characters)
and returns a draft summary, detected category/material/location/quantity, missing
details, and follow-up questions. It does not create an enquiry, contact a vendor,
calculate a quote, or make a procurement decision.

### Current provider status

The current provider is `RULE_BASED_FALLBACK`. It uses deterministic extraction and
is intentionally labelled as such; it is not represented as a hosted LLM response.
This keeps the feature testable without an API key and avoids local model downloads.

### Security and operational rules

- The endpoint remains under the existing admin-protected `/api/**` security rule.
- No provider API key is stored in source code or sent to the browser.
- The assistant only prepares a draft; a human must review it before saving or sending.
- Do not send customer contact details, confidential drawings, or sensitive project
  documents to an external model without an approved data-handling policy.
- A future hosted provider must have timeouts, bounded input/output tokens, usage
  limits, redacted logs, and a deterministic fallback.

## Next phases

1. Add an optional hosted LLM provider behind `EnquiryAssistantService`, configured
   exclusively through deployment secrets and disabled by default.
2. Add verified-workshop matching using only active, verified directory records.
3. Add quotation comparison assistance; keep all totals server-calculated and require
   human approval.
4. Add drawing extraction only after private object storage, access controls, and
   retention policies are validated.
