package in.fabritrack.scanning;

import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.repo.ProjectDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentScanResultServiceTest {
    @Mock
    private ProjectDocumentRepository documents;

    @InjectMocks
    private DocumentScanResultService service;

    @Test
    void claimsOnlyPendingScanDocuments() {
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_SCAN,
                DocumentScanStatus.SCANNING)).thenReturn(1);

        assertTrue(service.claimForScanning(7L));
        verify(documents).updateScanStatusIfCurrent(7L, DocumentScanStatus.PENDING_SCAN,
                DocumentScanStatus.SCANNING);
    }

    @Test
    void recordsCleanVerdictOnlyFromScanningState() {
        when(documents.updateScanStatusIfCurrent(7L, DocumentScanStatus.SCANNING,
                DocumentScanStatus.CLEAN)).thenReturn(1);

        assertTrue(service.recordVerdict(7L, ScanVerdict.CLEAN));
    }

    @Test
    void recordsInfectedVerdictWithoutMarkingClean() {
        when(documents.updateScanStatusIfCurrent(8L, DocumentScanStatus.SCANNING,
                DocumentScanStatus.INFECTED)).thenReturn(1);

        assertTrue(service.recordVerdict(8L, ScanVerdict.INFECTED));
    }

    @Test
    void staleOrDuplicateResultDoesNotChangeDocument() {
        when(documents.updateScanStatusIfCurrent(9L, DocumentScanStatus.SCANNING,
                DocumentScanStatus.CLEAN)).thenReturn(0);

        assertFalse(service.recordVerdict(9L, ScanVerdict.CLEAN));
    }

    @Test
    void scannerFailureIsNeverClean() {
        when(documents.updateScanStatusIfCurrent(10L, DocumentScanStatus.SCANNING,
                DocumentScanStatus.SCAN_FAILED)).thenReturn(1);

        assertTrue(service.recordScannerFailure(10L));
    }

    @Test
    void rejectsInvalidIdsAndNullVerdicts() {
        assertThrows(IllegalArgumentException.class, () -> service.claimForScanning(0));
        assertThrows(IllegalArgumentException.class, () -> service.claimForScanning(-1));
        assertThrows(IllegalArgumentException.class, () -> service.recordVerdict(1, null));
        assertThrows(IllegalArgumentException.class, () -> service.recordVerdict(0, ScanVerdict.CLEAN));
        assertThrows(IllegalArgumentException.class, () -> service.recordScannerFailure(0));
        verifyNoInteractions(documents);
    }
}
