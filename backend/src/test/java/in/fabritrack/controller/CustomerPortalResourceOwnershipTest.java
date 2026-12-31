package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectUpdate;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerPortalResourceOwnershipTest {
    private CustomerRepository customers;
    private ProjectRepository projects;
    private QuotationRepository quotations;
    private ProjectUpdateRepository updates;
    private HttpSession session;
    private CustomerPortalController controller;

    @BeforeEach
    void setUp() {
        customers = mock(CustomerRepository.class);
        projects = mock(ProjectRepository.class);
        quotations = mock(QuotationRepository.class);
        updates = mock(ProjectUpdateRepository.class);
        session = mock(HttpSession.class);
        controller = new CustomerPortalController(customers, mock(EnquiryRepository.class),
                projects, quotations, updates, mock(CustomerFeedbackRepository.class),
                mock(PaymentRepository.class), mock(PasswordEncoder.class));
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        Customer customer = new Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
    }

    @Test
    void customerCannotDownloadAnotherCustomersQuotationPdf() throws Exception {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 99L;
        when(quotations.findById(22L)).thenReturn(Optional.of(quotation));
        HttpServletResponse response = mock(HttpServletResponse.class);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.downloadMyQuotation(22L, session, response));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(response);
    }

    @Test
    void customerCannotReadAnotherCustomersProjectUpdates() {
        Project project = new Project();
        project.id = 33L;
        project.customerId = 99L;
        when(projects.findById(33L)).thenReturn(Optional.of(project));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.myProjectUpdates(33L, session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(updates);
    }

    @Test
    void customerCanReadUpdatesForTheirOwnProject() {
        Project project = new Project();
        project.id = 33L;
        project.customerId = 7L;
        when(projects.findById(33L)).thenReturn(Optional.of(project));
        ProjectUpdate update = mock(ProjectUpdate.class);
        when(updates.findByProjectIdOrderByCreatedAtDesc(33L)).thenReturn(List.of(update));

        List<ProjectUpdate> result = controller.myProjectUpdates(33L, session);

        assertEquals(1, result.size());
        assertSame(update, result.get(0));
        verify(updates).findByProjectIdOrderByCreatedAtDesc(33L);
    }
}
