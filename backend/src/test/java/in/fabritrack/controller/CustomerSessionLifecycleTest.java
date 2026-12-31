package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerSessionLifecycleTest {
    private CustomerRepository customers;
    private PasswordEncoder passwordEncoder;
    private HttpSession session;
    private HttpServletRequest request;
    private CustomerPortalController controller;

    @BeforeEach
    void setUp() {
        customers = mock(CustomerRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        session = mock(HttpSession.class);
        request = mock(HttpServletRequest.class);
        controller = new CustomerPortalController(customers, mock(EnquiryRepository.class),
                mock(ProjectRepository.class), mock(QuotationRepository.class),
                mock(ProjectUpdateRepository.class), mock(CustomerFeedbackRepository.class),
                mock(PaymentRepository.class), passwordEncoder);
    }

    @Test
    void successfulLoginRotatesSessionIdBeforeSettingCustomerIdentity() {
        Customer customer = new Customer();
        customer.id = 17L;
        customer.email = "customer@example.com";
        customer.passwordHash = "encoded";
        when(customers.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(customer));
        when(passwordEncoder.matches("StrongPass123", "encoded")).thenReturn(true);

        var result = controller.login(java.util.Map.of(
                "email", "customer@example.com", "password", "StrongPass123"), session, request);

        verify(request).changeSessionId();
        verify(session).setAttribute("FABRITRACK_CUSTOMER_ID", 17L);
        assertEquals(17L, result.get("id"));
    }

    @Test
    void failedLoginDoesNotRotateSessionOrSetCustomerIdentity() {
        Customer customer = new Customer();
        customer.id = 17L;
        customer.email = "customer@example.com";
        customer.passwordHash = "encoded";
        when(customers.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(customer));
        when(passwordEncoder.matches("WrongPass123", "encoded")).thenReturn(false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.login(java.util.Map.of(
                        "email", "customer@example.com", "password", "WrongPass123"), session, request));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(request, never()).changeSessionId();
        verify(session, never()).setAttribute(eq("FABRITRACK_CUSTOMER_ID"), any());
    }

    @Test
    void logoutInvalidatesTheCurrentSession() {
        controller.logout(session);

        verify(session).invalidate();
    }
}
