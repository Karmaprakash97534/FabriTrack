package in.fabritrack.scanning;

import in.fabritrack.model.DocumentScanStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DocumentScanStateMachineTest {

    @Test
    void allowsOnlyExpectedForwardTransitions() {
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.PENDING_UPLOAD, DocumentScanStatus.PENDING_SCAN));
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.SCANNING));
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCANNING, DocumentScanStatus.CLEAN));
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCANNING, DocumentScanStatus.INFECTED));
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCANNING, DocumentScanStatus.SCAN_FAILED));
        assertTrue(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCAN_FAILED, DocumentScanStatus.PENDING_SCAN));
    }

    @Test
    void preventsSkippingScannerAndUnsafeTerminalTransitions() {
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.CLEAN));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.PENDING_UPLOAD, DocumentScanStatus.INFECTED));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.INFECTED, DocumentScanStatus.CLEAN));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.EXPIRED, DocumentScanStatus.PENDING_SCAN));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.CLEAN, DocumentScanStatus.PENDING_SCAN));
    }

    @Test
    void rejectsNullAndNoOpTransitions() {
        assertFalse(DocumentScanStateMachine.canTransition(null, DocumentScanStatus.CLEAN));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCANNING, null));
        assertFalse(DocumentScanStateMachine.canTransition(
                DocumentScanStatus.SCANNING, DocumentScanStatus.SCANNING));
    }

    @Test
    void requireTransitionThrowsForInvalidTransition() {
        assertDoesNotThrow(() -> DocumentScanStateMachine.requireTransition(
                DocumentScanStatus.SCANNING, DocumentScanStatus.CLEAN));
        assertThrows(IllegalStateException.class, () ->
                DocumentScanStateMachine.requireTransition(
                        DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.CLEAN));
    }
}
