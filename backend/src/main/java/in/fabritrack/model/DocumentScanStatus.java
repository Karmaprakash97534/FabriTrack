package in.fabritrack.model;

/**
 * Malware-scan lifecycle for customer-uploaded project documents.
 *
 * CLEAN is the only state that may be exposed for download.
 * A null value is reserved for legacy rows until a reviewed data migration
 * has classified them; null must never be interpreted as CLEAN.
 */
public enum DocumentScanStatus {
    PENDING_UPLOAD,
    PENDING_SCAN,
    SCANNING,
    CLEAN,
    INFECTED,
    SCAN_FAILED,
    EXPIRED
}
