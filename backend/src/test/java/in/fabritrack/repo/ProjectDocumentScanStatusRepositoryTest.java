package in.fabritrack.repo;

import in.fabritrack.model.DocumentScanStatus;
import in.fabritrack.model.ProjectDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ProjectDocumentScanStatusRepositoryTest {

    @Autowired
    private ProjectDocumentRepository documents;

    @Test
    void compareAndSetUpdatesOnlyWhenExpectedStateMatches() {
        ProjectDocument document = saveDocument(DocumentScanStatus.PENDING_SCAN);

        int updated = documents.updateScanStatusIfCurrent(
                document.id, DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.SCANNING);

        assertThat(updated).isEqualTo(1);
        assertThat(documents.findById(document.id))
                .get()
                .extracting(saved -> saved.scanStatus)
                .isEqualTo(DocumentScanStatus.SCANNING);
    }

    @Test
    void staleDuplicateUpdateChangesNoRows() {
        ProjectDocument document = saveDocument(DocumentScanStatus.SCANNING);

        int updated = documents.updateScanStatusIfCurrent(
                document.id, DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.CLEAN);

        assertThat(updated).isZero();
        assertThat(documents.findById(document.id))
                .get()
                .extracting(saved -> saved.scanStatus)
                .isEqualTo(DocumentScanStatus.SCANNING);
    }

    @Test
    void onlyOneUploadCompletionClaimCanWin() {
        ProjectDocument document = saveDocument(DocumentScanStatus.PENDING_UPLOAD);

        int firstClaim = documents.updateScanStatusIfCurrent(
                document.id, DocumentScanStatus.PENDING_UPLOAD, DocumentScanStatus.PENDING_SCAN);
        int secondClaim = documents.updateScanStatusIfCurrent(
                document.id, DocumentScanStatus.PENDING_UPLOAD, DocumentScanStatus.PENDING_SCAN);

        assertThat(firstClaim).isEqualTo(1);
        assertThat(secondClaim).isZero();
        assertThat(documents.findById(document.id))
                .get()
                .extracting(saved -> saved.scanStatus)
                .isEqualTo(DocumentScanStatus.PENDING_SCAN);
    }

    @Test
    void legacyNullStateCannotBeMatchedAsCleanOrOtherState() {
        ProjectDocument document = saveDocument(null);

        int updated = documents.updateScanStatusIfCurrent(
                document.id, DocumentScanStatus.PENDING_SCAN, DocumentScanStatus.CLEAN);

        assertThat(updated).isZero();
        assertThat(documents.findById(document.id)).get().extracting(saved -> saved.scanStatus).isNull();
    }

    private ProjectDocument saveDocument(DocumentScanStatus status) {
        ProjectDocument document = new ProjectDocument();
        document.customerId = 101L;
        document.projectId = 202L;
        document.objectKey = "test/document-" + java.util.UUID.randomUUID() + ".pdf";
        document.originalFileName = "document.pdf";
        document.contentType = "application/pdf";
        document.expectedSizeBytes = 128L;
        document.scanStatus = status;
        return documents.saveAndFlush(document);
    }
}
