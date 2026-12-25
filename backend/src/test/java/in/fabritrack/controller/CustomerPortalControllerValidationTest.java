package in.fabritrack.controller;

import in.fabritrack.repo.CustomerRepository;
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
    void registrationRejectsNullBodyAsBadRequest() {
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
    void profileUpdateRejectsNullBodyAsBadRequest() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateProfile(null, session));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(customers, never()).save(any());
    }

    @Test
    void enquiryCreationRejectsNullBodyAsBadRequest() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createEnquiry(null, session));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(enquiries, never()).save(any());
    }

    @Test
    void enquiryCreationTrimsWorkTypeBeforeSaving() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        customer.fullName = "Test Customer";
        customer.phone = "9876543210";
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        when(enquiries.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        in.fabritrack.model.Enquiry input = new in.fabritrack.model.Enquiry();
        input.workType = "  Fabrication  ";
        in.fabritrack.model.Enquiry saved = controller.createEnquiry(input, session);

        assertEquals("Fabrication", saved.workType);
        verify(enquiries).save(any());
    }

    @Test
    void feedbackSubmissionRejectsNullBodyAsBadRequest() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(null, session));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(feedback, never()).save(any());
    }


    @Test
    void feedbackRejectsFractionalRating() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        Map<String,Object> body = new java.util.HashMap<>();
        body.put("projectId", 10);
        body.put("rating", 4.5);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(body, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(projects, never()).findById(anyLong());
        verify(feedback, never()).save(any());
    }

    @Test
    void feedbackRejectsFractionalProjectId() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        Map<String,Object> body = new java.util.HashMap<>();
        body.put("projectId", 10.5);
        body.put("rating", 5);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(body, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(projects, never()).findById(anyLong());
        verify(feedback, never()).save(any());
    }

    @Test
    void feedbackTreatsNullCommentsAsEmptyText() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        in.fabritrack.model.Project project = new in.fabritrack.model.Project();
        project.id = 10L;
        project.customerId = 7L;
        project.status = "COMPLETED";
        when(projects.findById(10L)).thenReturn(java.util.Optional.of(project));
        when(feedback.existsByCustomerIdAndProjectId(7L, 10L)).thenReturn(false);
        when(feedback.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Map<String,Object> body = new java.util.HashMap<>();
        body.put("projectId", 10);
        body.put("rating", 5);
        body.put("comments", null);

        in.fabritrack.model.CustomerFeedback saved = controller.submitFeedback(body, session);

        assertEquals("", saved.comments);
        verify(feedback).save(any());
    }

    @Test
    void feedbackRejectsNonTextCommentsBeforeProjectLookup() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        Map<String,Object> body = new java.util.HashMap<>();
        body.put("projectId", 10);
        body.put("rating", 5);
        body.put("comments", Map.of("unexpected", "object"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(body, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(projects, never()).findById(anyLong());
        verify(feedback, never()).save(any());
    }

    @Test
    void feedbackRejectsOversizedCommentsBeforeProjectLookup() {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        in.fabritrack.model.Customer customer = new in.fabritrack.model.Customer();
        customer.id = 7L;
        when(customers.findById(7L)).thenReturn(java.util.Optional.of(customer));
        Map<String,Object> body = new java.util.HashMap<>();
        body.put("projectId", 10);
        body.put("rating", 5);
        body.put("comments", "x".repeat(1501));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.submitFeedback(body, session));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(projects, never()).findById(anyLong());
        verify(feedback, never()).save(any());
    }

}
