package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.repo.*;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerEnquiryValidationTest {
    private EnquiryRepository enquiries;
    private ApiController controller;
    private Enquiry existing;

    @BeforeEach
    void setUp() {
        enquiries = mock(EnquiryRepository.class);
        controller = new ApiController(enquiries, mock(WorkerRepository.class),
                mock(ProjectRepository.class), mock(QuotationRepository.class),
                mock(CustomerRepository.class), mock(ProjectUpdateRepository.class),
                mock(PaymentRepository.class));
        existing = new Enquiry();
        existing.id = 12L;
        when(enquiries.findById(12L)).thenReturn(Optional.of(existing));
        when(enquiries.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void updateRejectsNullRequestBodyBeforeDatabaseLookup() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateEnquiry(12L, null));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).findById(any());
        verify(enquiries, never()).save(any());
    }

    @Test
    void updateRejectsEnquiryFieldsBeyondColumnLimits() {
        Enquiry input = validInput();
        input.notes = "x".repeat(2001);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateEnquiry(12L, input));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any());
    }

    @Test
    void updateRejectsQuantityOutsideSupportedRange() {
        Enquiry input = validInput();
        input.quantity = 10001;

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateEnquiry(12L, input));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any());
    }

    @Test
    void updateRejectsNegativeQuantityInsteadOfSilentlyChangingItToOne() {
        Enquiry input = validInput();
        input.quantity = -2;

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateEnquiry(12L, input));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any());
    }

    @Test
    void updateTrimsTextAndDefaultsMissingQuantity() {
        Enquiry input = validInput();
        input.customerName = "  Acme Fabrication  ";
        input.phone = "  9876543210  ";
        input.workType = "  Industrial Shed  ";
        input.material = "  MS  ";
        input.quantity = null;

        Enquiry saved = controller.updateEnquiry(12L, input);

        assertEquals("Acme Fabrication", saved.customerName);
        assertEquals("9876543210", saved.phone);
        assertEquals("Industrial Shed", saved.workType);
        assertEquals("MS", saved.material);
        assertEquals(1, saved.quantity);
        verify(enquiries).save(existing);
    }

    private Enquiry validInput() {
        Enquiry input = new Enquiry();
        input.customerName = "Acme Fabrication";
        input.phone = "9876543210";
        input.workType = "Industrial Shed";
        input.quantity = 5;
        return input;
    }
}
