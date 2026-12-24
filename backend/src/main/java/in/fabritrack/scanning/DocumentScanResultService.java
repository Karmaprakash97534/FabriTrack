package in.fabritrack.scanning;

import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.repo.ProjectDocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists scan lifecycle changes using compare-and-set updates.
 * A false return means the document was missing or another actor already changed it.
 *
 * SECURITY LIMITATION: this is a lifecycle foundation, not a production result
 * acceptance boundary. Its current updates compare only document ID and status;
 * they do not bind a verdict to an S3 VersionId or scan-attempt ID. Do not wire
 * this service to an SQS worker or externally reachable result endpoint until
 * those identities are persisted and included in every claim/result conditional update.
 */
@Service
public class DocumentScanResultService {
    private final ProjectDocumentRepository documents;

    public DocumentScanResultService(ProjectDocumentRepository documents) {
        this.documents = documents;
    }

    @Transactional
    public boolean claimForScanning(long documentId) {
        return transition(documentId, DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.SCANNING);
    }

    @Transactional
    public boolean recordVerdict(long documentId, ScanVerdict verdict) {
        if (verdict == null) {
            throw new IllegalArgumentException("Scan verdict is required");
        }
        DocumentScanStatus target = switch (verdict) {
            case CLEAN -> DocumentScanStatus.CLEAN;
            case INFECTED -> DocumentScanStatus.INFECTED;
        };
        return transition(documentId, DocumentScanStatus.SCANNING, target);
    }

    @Transactional
    public boolean recordScannerFailure(long documentId) {
        return transition(documentId, DocumentScanStatus.SCANNING, DocumentScanStatus.SCAN_FAILED);
    }

    private boolean transition(long documentId, DocumentScanStatus expected, DocumentScanStatus target) {
        if (documentId < 1) {
            throw new IllegalArgumentException("Document ID must be positive");
        }
        DocumentScanStateMachine.requireTransition(expected, target);
        return documents.updateScanStatusIfCurrent(documentId, expected, target) == 1;
    }
}
