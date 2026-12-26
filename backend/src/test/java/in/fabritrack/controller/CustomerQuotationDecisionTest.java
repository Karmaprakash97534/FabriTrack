package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.*;
import java.util.Map;
import java.util.Optional;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerQuotationDecisionTest {
    private CustomerRepository customers;
    private QuotationRepository quotations;
    private ProjectRepository projects;
    private HttpSession session;
    private CustomerPortalController controller;

    @BeforeEach
    void setUp() {
        customers = mock(CustomerRepository.class);
        quotations = mock(QuotationRepository.class);
        projects = mock(ProjectRepository.class);
        session = mock(HttpSession.class);
        controller = new CustomerPortalController(customers, mock(EnquiryRepository.class),
            projects, quotations, mock(ProjectUpdateRepository.class),
            mock(CustomerFeedbackRepository.class), mock(PaymentRepository.class),
            mock(PasswordEncoder.class));
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        Customer customer = new Customer();
        customer.id = 7L;
        customer.fullName = "Test Customer";
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
    }

    @Test
    void customerCanApproveTheirOwnSentQuotation() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> call.getArgument(0));

        Quotation result = controller.decideOnQuotation(22L, Map.of("decision", "approved"), session);

        assertEquals("APPROVED", result.status);
        verify(quotations).save(quotation);
        verify(projects).save(argThat(project ->
            project.quotationId.equals(22L)
                && project.customerId.equals(7L)
                && project.customerName.equals("Test Customer")
                && project.status.equals("PLANNING")
                && project.deliveryStatus.equals("NOT_SCHEDULED")));
    }

    @Test
    void approvalDoesNotCreateDuplicateProjectForQuotation() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> call.getArgument(0));
        when(projects.findFirstByQuotationId(22L)).thenReturn(Optional.of(new in.fabritrack.model.Project()));

        controller.decideOnQuotation(22L, Map.of("decision", "APPROVED"), session);

        verify(projects, never()).save(any(in.fabritrack.model.Project.class));
    }

    @Test
    void rejectionDoesNotCreateProject() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> call.getArgument(0));

        controller.decideOnQuotation(22L, Map.of("decision", "REJECTED"), session);

        verify(projects, never()).save(any(in.fabritrack.model.Project.class));
    }

    @Test
    void customerCannotDecideOnAnotherCustomersQuotation() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 99L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of("decision", "APPROVED"), session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void draftQuotationCannotBeApproved() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "DRAFT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of("decision", "APPROVED"), session));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void invalidDecisionIsRejected() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of("decision", "PAID"), session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void missingDecisionIsRejectedAsBadRequest() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "SENT";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of(), session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void quotationCannotBeDecidedTwice() {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 7L;
        quotation.status = "APPROVED";
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of("decision", "REJECTED"), session));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void missingQuotationReturnsNotFound() {
        when(quotations.findByIdForUpdate(22L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.decideOnQuotation(22L, Map.of("decision", "APPROVED"), session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(quotations, never()).save(any(Quotation.class));
    }
}
