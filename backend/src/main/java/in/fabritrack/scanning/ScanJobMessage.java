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
        if (!isSafeObjectKey(objectKey)) {
            throw new IllegalArgumentException("Object key must be a safe relative S3 key");
        }
        if (s3VersionId == null || s3VersionId.isBlank() || containsControlCharacter(s3VersionId)) {
            throw new IllegalArgumentException("S3 VersionId is required and must not contain control characters");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("Creation timestamp is required");
        }
    }

    private static boolean isSafeObjectKey(String key) {
        if (key == null || key.isBlank() || key.startsWith("/") || key.indexOf('\\\\') >= 0
                || containsControlCharacter(key)) {
            return false;
        }
        for (String segment : key.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsControlCharacter(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
