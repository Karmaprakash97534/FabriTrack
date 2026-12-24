package in.fabritrack.scanning;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ScanJobMessageTest {

    private final UUID eventId = UUID.randomUUID();
    private final Instant createdAt = Instant.parse("2026-12-24T12:00:00Z");

    @Test
    void acceptsCompleteVersionBoundMessage() {
        ScanJobMessage message = new ScanJobMessage(
                1, eventId, 42L, "customer-documents/42/file.pdf", "s3-version-abc", createdAt);

        assertEquals(1, message.schemaVersion());
        assertEquals(eventId, message.eventId());
        assertEquals(42L, message.documentId());
        assertEquals("s3-version-abc", message.s3VersionId());
    }

    @Test
    void rejectsUnsupportedSchemaVersion() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(2, eventId, 42L, "docs/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsMissingEventId() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, null, 42L, "docs/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsNonPositiveDocumentId() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 0L, "docs/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsBlankObjectKey() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "  ", "version-1", createdAt));
    }

    @Test
    void rejectsAbsoluteObjectKey() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "/docs/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsTraversalObjectKey() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/../private/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsDotObjectKeySegment() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/./file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsNegativeDocumentId() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L * -1, "docs/file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsEmptyObjectKeySegment() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs//file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsBackslashInObjectKey() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs\\private\\file.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsObjectKeyWithControlCharacters() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/\nfile.pdf", "version-1", createdAt));
    }

    @Test
    void rejectsMissingS3VersionId() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/file.pdf", " ", createdAt));
    }

    @Test
    void rejectsVersionIdWithControlCharacters() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/file.pdf", "version\n1", createdAt));
    }

    @Test
    void rejectsMissingCreationTime() {
        assertThrows(IllegalArgumentException.class, () ->
                new ScanJobMessage(1, eventId, 42L, "docs/file.pdf", "version-1", null));
    }
}
