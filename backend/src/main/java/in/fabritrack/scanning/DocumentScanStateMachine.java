package in.fabritrack.scanning;

import in.fabritrack.model.DocumentScanStatus;

/**
 * Centralizes permitted document scan lifecycle transitions.
 *
 * This is a domain guard, not a replacement for conditional database updates:
 * callers must still persist transitions with an expected-current-state check.
 */
public final class DocumentScanStateMachine {
    private DocumentScanStateMachine() {
    }

    public static boolean canTransition(DocumentScanStatus from, DocumentScanStatus to) {
        if (from == null || to == null || from == to) {
            return false;
        }

        return switch (from) {
            case PENDING_UPLOAD -> to == DocumentScanStatus.PENDING_SCAN
                    || to == DocumentScanStatus.EXPIRED;
            case PENDING_SCAN -> to == DocumentScanStatus.SCANNING
                    || to == DocumentScanStatus.EXPIRED;
            case SCANNING -> to == DocumentScanStatus.CLEAN
                    || to == DocumentScanStatus.INFECTED
                    || to == DocumentScanStatus.SCAN_FAILED;
            case SCAN_FAILED -> to == DocumentScanStatus.PENDING_SCAN
                    || to == DocumentScanStatus.EXPIRED;
            case CLEAN, INFECTED, EXPIRED -> false;
        };
    }

    public static void requireTransition(DocumentScanStatus from, DocumentScanStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateException("Invalid document scan transition: "
                    + from + " -> " + to);
        }
    }
}
