package in.fabritrack.controller;

import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.model.Customer;
import in.fabritrack.model.Project;
import in.fabritrack.model.CustomerFeedback;
import in.fabritrack.repo.EnquiryRepository;
import in.fabritrack.repo.ProjectRepository;
import in.fabritrack.repo.QuotationRepository;
import in.fabritrack.repo.ProjectUpdateRepository;
import in.fabritrack.repo.CustomerFeedbackRepository;
import in.fabritrack.repo.PaymentRepository;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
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
    void profileUpdateRejectsNullBodyWithBadRequest() {
        Customer customer = new Customer();
        customer.id = 7L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateProfile(null, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(customers, never()).save(any());
    }

    @Test
    void enquiryCreationRejectsNullBodyWithBadRequest() {
        Customer customer = new Customer();
        customer.id = 7L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createEnquiry(null, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any());
    }

    @Test
    void registrationRejectsNullBodyWithBadRequest() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.register(null, session, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(customers, never()).save(any());
    }

    @Test
    void loginRejectsNullBodyWithoutDatabaseLookup() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.login(null, session, request));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(customers, never()).findByEmailIgnoreCase(anyString());
    }


    @Test
    void successfulLoginRotatesSessionIdAndStoresCustomerIdentity() {
        Customer customer = new Customer();
        customer.id = 21L;
        customer.fullName = "Test Customer";
        customer.email = "customer@example.com";
        customer.phone = "9876543210";
        customer.passwordHash = "encoded";
        when(customers.findByEmailIgnoreCase("customer@example.com"))
                .thenReturn(java.util.Optional.of(customer));
        when(passwordEncoder.matches("StrongPass123", "encoded")).thenReturn(true);

        controller.login(Map.of("email", "customer@example.com", "password", "StrongPass123"),
                session, request);

        verify(request).changeSessionId();
        verify(session).setAttribute("FABRITRACK_CUSTOMER_ID", 21L);
    }

    @Test
    void logoutInvalidatesCustomerSession() {
        controller.logout(session);

        verify(session).invalidate();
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

    @Test
    void feedbackRejectsNullBodyWithBadRequest() {
        Customer customer = new Customer();
        customer.id = 7L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(null, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(feedback, never()).save(any());
    }

    @Test
    void feedbackRejectsFractionalRatingInsteadOfTruncatingIt() {
        Customer customer = new Customer();
        customer.id = 7L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(Map.of("projectId", 12, "rating", 4.8), session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(projects, never()).findByIdForUpdate(any());
        verify(feedback, never()).save(any());
    }

    @Test
    void feedbackTreatsNullCommentsAsEmptyText() {
        Customer customer = new Customer();
        customer.id = 7L;
        Project project = new Project();
        project.id = 12L;
        project.customerId = 7L;
        project.status = "COMPLETED";
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        when(projects.findByIdForUpdate(12L)).thenReturn(java.util.Optional.of(project));
        when(feedback.existsByCustomerIdAndProjectId(7L, 12L)).thenReturn(false);

        controller.submitFeedback(new java.util.HashMap<>() {{
            put("projectId", 12);
            put("rating", 5);
            put("comments", null);
        }}, session);

        org.mockito.ArgumentCaptor<CustomerFeedback> captor =
                org.mockito.ArgumentCaptor.forClass(CustomerFeedback.class);
        verify(feedback).save(captor.capture());
        assertEquals("", captor.getValue().comments);
    }

    @Test
    void concurrentDuplicateRegistrationReturnsConflict() {
        Map<String, String> body = Map.of(
                "fullName", "Test Customer",
                "email", "customer@example.com",
                "phone", "9876543210",
                "password", "StrongPass123");
        when(customers.existsByEmailIgnoreCase("customer@example.com")).thenReturn(false, true);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("encoded");
        when(customers.save(any())).thenThrow(new DataIntegrityViolationException("unique email"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.register(body, session, request));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(request, never()).changeSessionId();
    }


    @Test
    void customerCannotReadAnotherCustomersProjectUpdates() {
        Customer customer = new Customer();
        customer.id = 7L;
        Project otherProject = new Project();
        otherProject.id = 12L;
        otherProject.customerId = 99L;
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        when(projects.findById(12L)).thenReturn(java.util.Optional.of(otherProject));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.myProjectUpdates(12L, session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(projectUpdates, never()).findByProjectIdOrderByCreatedAtDesc(12L);
    }

    @Test
    void customerCannotSubmitFeedbackForAnotherCustomersProject() {
        Customer customer = new Customer();
        customer.id = 7L;
        Project otherProject = new Project();
        otherProject.id = 12L;
        otherProject.customerId = 99L;
        otherProject.status = "COMPLETED";
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        when(projects.findByIdForUpdate(12L)).thenReturn(java.util.Optional.of(otherProject));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(Map.of("projectId", 12, "rating", 5), session));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(feedback, never()).save(any());
    }
}
