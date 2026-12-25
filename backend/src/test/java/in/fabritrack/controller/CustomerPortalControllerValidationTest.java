package in.fabritrack.controller;

import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.repo.QuotationRepository;
import in.fabritrack.repo.ProjectUpdateRepository;
import in.fabritrack.repo.CustomerFeedbackRepository;
import in.fabritrack.repo.PaymentRepository;
import in.fabritrack.model.Customer;
import in.fabritrack.model.Project;
import in.fabritrack.model.Quotation;
import java.util.Optional;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CustomerPortalControllerValidationTest {
    private CustomerRepository customers;
    private EnquiryRepository enquiries;
    private ProjectRepository projects;
    private QuotationRepository quotations;
    private ProjectUpdateRepository projectUpdates;
    private CustomerFeedbackRepository feedback;
    private PaymentRepository payments;
    private PasswordEncoder passwordEncoder;
    private HttpSession session;
    private HttpServletRequest request;
    private CustomerPortalController controller;

    @BeforeEach
    void setUp() {
        customers = mock(CustomerRepository.class);
        enquiries = mock(EnquiryRepository.class);
        projects = mock(ProjectRepository.class);
        quotations = mock(QuotationRepository.class);
        projectUpdates = mock(ProjectUpdateRepository.class);
        feedback = mock(CustomerFeedbackRepository.class);
        payments = mock(PaymentRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        session = mock(HttpSession.class);
        request = mock(HttpServletRequest.class);
        controller = new CustomerPortalController(customers, enquiries, projects, quotations,
                projectUpdates, feedback, payments, passwordEncoder);
    }

    @Test
    void customerCannotReadAnotherCustomersProjectUpdates() {
        Customer signedIn = new Customer();
        signedIn.id = 10L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(10L);
        when(customers.findById(10L)).thenReturn(Optional.of(signedIn));

        Project anotherCustomersProject = new Project();
        anotherCustomersProject.id = 55L;
        anotherCustomersProject.customerId = 20L;
        when(projects.findById(55L)).thenReturn(Optional.of(anotherCustomersProject));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.myProjectUpdates(55L, session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(projectUpdates, never()).findByProjectIdOrderByCreatedAtDesc(55L);
    }

    @Test
    void customerCannotDecideAnotherCustomersQuotation() {
        Customer signedIn = new Customer();
        signedIn.id = 10L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(10L);
        when(customers.findById(10L)).thenReturn(Optional.of(signedIn));

        Quotation anotherCustomersQuotation = new Quotation();
        anotherCustomersQuotation.id = 77L;
        anotherCustomersQuotation.customerId = 20L;
        anotherCustomersQuotation.status = "SENT";
        when(quotations.findById(77L)).thenReturn(Optional.of(anotherCustomersQuotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.decideOnQuotation(77L, Map.of("decision", "APPROVED"), session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(quotations, never()).save(any());
    }

    @Test
    void customerCannotSubmitFeedbackForAnotherCustomersProject() {
        Customer signedIn = new Customer();
        signedIn.id = 10L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(10L);
        when(customers.findById(10L)).thenReturn(Optional.of(signedIn));

        Project anotherCustomersProject = new Project();
        anotherCustomersProject.id = 56L;
        anotherCustomersProject.customerId = 20L;
        anotherCustomersProject.status = "COMPLETED";
        when(projects.findById(56L)).thenReturn(Optional.of(anotherCustomersProject));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(Map.of("projectId", 56L, "rating", 5), session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(feedback, never()).save(any());
    }

    @Test
    void registrationRejectsFieldsLongerThanDatabaseColumns() {
        Map<String, String> body = Map.of(
                "fullName", "A".repeat(121),
                "email", "customer@example.com",
                "phone", "9876543210",
                "password", "StrongPass123");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.register(body, session, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(customers, never()).save(any());
    }

    @Test
    void registrationRejectsPasswordsBeyondBcryptUtf8Limit() {
        Map<String, String> body = Map.of(
                "fullName", "Test Customer",
                "email", "customer@example.com",
                "phone", "9876543210",
                "password", "é".repeat(37));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.register(body, session, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(customers, never()).save(any());
    }

    @Test
    void loginRejectsOversizedPasswordBeforeDatabaseLookup() {
        Map<String, String> body = Map.of(
                "email", "customer@example.com",
                "password", "X".repeat(73));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.login(body, session, request));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(customers, never()).findByEmailIgnoreCase(anyString());
    }
}
