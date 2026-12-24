package in.fabritrack.scanning;

import java.time.Instant;
import java.util.UUID;

/**
 * Versioned, minimal queue contract for a document scan request.
 *
 * This is only the message value object. It does not publish to SQS or claim
 * that an outbox/worker has been implemented.
 */
public record ScanJobMessage(
        int schemaVersion,
        UUID eventId,
        long documentId,
        String objectKey,
        String s3VersionId,
        Instant createdAt) {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public ScanJobMessage {
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported scan message schema version");
        }
        if (eventId == null) {
            throw new IllegalArgumentException("Event ID is required");
        }
        if (documentId < 1) {
            throw new IllegalArgumentException("Document ID must be positive");
        }
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("Object key is required");
        }
        if (s3VersionId == null || s3VersionId.isBlank()) {
            throw new IllegalArgumentException("S3 VersionId is required");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Creation timestamp is required");
        }
    }
}
