package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.repo.ProjectUpdateRepository;
import in.fabritrack.repo.PaymentRepository;
import in.fabritrack.repo.QuotationRepository;
import in.fabritrack.repo.WorkerRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerValidationTest {
    @Test
    void publicEnquiryCannotChooseIdCustomerStatusOrCreationTime() {
        EnquiryRepository enquiries = mock(EnquiryRepository.class);
        ApiController controller = new ApiController(
                enquiries,
                mock(WorkerRepository.class),
                mock(ProjectRepository.class),
                mock(QuotationRepository.class),
                mock(CustomerRepository.class),
                mock(ProjectUpdateRepository.class),
                mock(PaymentRepository.class));

        LocalDateTime forgedTimestamp = LocalDateTime.of(2000, 1, 1, 0, 0);
        Enquiry input = new Enquiry();
        input.id = 987L;
        input.customerId = 654L;
        input.customerName = "Test Customer";
        input.phone = "9876543210";
        input.workType = "Industrial Shed";
        input.quantity = 1;
        input.status = "APPROVED";
        input.createdAt = forgedTimestamp;

        when(enquiries.save(any(Enquiry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Enquiry saved = controller.addEnquiry(input);

        assertNull(saved.id, "A public submission must always create a new record");
        assertNull(saved.customerId, "A public submission must not attach itself to another customer");
        assertEquals("NEW", saved.status, "A public submission must start in NEW status");
        assertNotNull(saved.createdAt);
        assertNotEquals(forgedTimestamp, saved.createdAt, "A public caller must not backdate an enquiry");
        verify(enquiries).save(input);
    }

    @Test
    void enquiryUpdateRejectsUnknownStatusAndNormalizesValidStatus() {
        EnquiryRepository enquiries = mock(EnquiryRepository.class);
        ApiController controller = new ApiController(
                enquiries, mock(WorkerRepository.class), mock(ProjectRepository.class),
                mock(QuotationRepository.class), mock(CustomerRepository.class),
                mock(ProjectUpdateRepository.class), mock(PaymentRepository.class));
        Enquiry existing = new Enquiry();
        existing.id = 2L;
        when(enquiries.findById(2L)).thenReturn(Optional.of(existing));
        when(enquiries.save(any(Enquiry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Enquiry invalid = new Enquiry();
        invalid.customerName = "Test Customer";
        invalid.phone = "9876543210";
        invalid.workType = "Industrial Shed";
        invalid.status = "HACKED";
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> controller.updateEnquiry(2L, invalid));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any(Enquiry.class));

        Enquiry valid = new Enquiry();
        valid.customerName = "Test Customer";
        valid.phone = "9876543210";
        valid.workType = "Industrial Shed";
        valid.status = " contacted ";
        Enquiry saved = controller.updateEnquiry(2L, valid);
        assertEquals("CONTACTED", saved.status);
        verify(enquiries).save(existing);
    }

    @Test
    void enquiryUpdateRejectsOversizedFieldsAndQuantity() {
        EnquiryRepository enquiries = mock(EnquiryRepository.class);
        ApiController controller = new ApiController(
                enquiries,
                mock(WorkerRepository.class),
                mock(ProjectRepository.class),
                mock(QuotationRepository.class),
                mock(CustomerRepository.class),
                mock(ProjectUpdateRepository.class),
                mock(PaymentRepository.class));
        Enquiry existing = new Enquiry();
        existing.id = 1L;
        when(enquiries.findById(1L)).thenReturn(Optional.of(existing));

        Enquiry oversized = new Enquiry();
        oversized.customerName = "A".repeat(121);
        oversized.phone = "9876543210";
        oversized.workType = "Industrial Shed";
        ResponseStatusException lengthError = assertThrows(
                ResponseStatusException.class, () -> controller.updateEnquiry(1L, oversized));
        assertEquals(HttpStatus.BAD_REQUEST, lengthError.getStatusCode());

        Enquiry excessiveQuantity = new Enquiry();
        excessiveQuantity.customerName = "Test Customer";
        excessiveQuantity.phone = "9876543210";
        excessiveQuantity.workType = "Industrial Shed";
        excessiveQuantity.quantity = 10001;
        ResponseStatusException quantityError = assertThrows(
                ResponseStatusException.class, () -> controller.updateEnquiry(1L, excessiveQuantity));
        assertEquals(HttpStatus.BAD_REQUEST, quantityError.getStatusCode());
        verify(enquiries, never()).save(any(Enquiry.class));
    }
}
