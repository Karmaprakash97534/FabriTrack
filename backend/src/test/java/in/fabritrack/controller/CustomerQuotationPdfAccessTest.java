package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerQuotationPdfAccessTest {
    private CustomerRepository customers;
    private QuotationRepository quotations;
    private HttpSession session;
    private HttpServletResponse response;
    private CustomerPortalController controller;

    @BeforeEach
    void setUp() {
        customers = mock(CustomerRepository.class);
        quotations = mock(QuotationRepository.class);
        session = mock(HttpSession.class);
        response = mock(HttpServletResponse.class);
        controller = new CustomerPortalController(customers, mock(EnquiryRepository.class),
            mock(ProjectRepository.class), quotations, mock(ProjectUpdateRepository.class),
            mock(CustomerFeedbackRepository.class), mock(PaymentRepository.class),
            mock(PasswordEncoder.class));
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(7L);
        Customer customer = new Customer();
        customer.id = 7L;
        customer.fullName = "Test Customer";
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
    }

    @Test
    void customerCannotDownloadAnotherCustomersQuotationPdf() throws IOException {
        Quotation quotation = new Quotation();
        quotation.id = 22L;
        quotation.customerId = 99L;
        when(quotations.findById(22L)).thenReturn(Optional.of(quotation));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.downloadMyQuotation(22L, session, response));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(response, never()).getOutputStream();
    }

    @Test
    void customerCannotDownloadMissingQuotationPdf() throws IOException {
        when(quotations.findById(22L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.downloadMyQuotation(22L, session, response));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(response, never()).getOutputStream();
    }

    @Test
    void unauthenticatedCustomerCannotDownloadQuotationPdf() throws IOException {
        when(session.getAttribute("FABRITRACK_CUSTOMER_ID")).thenReturn(null);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.downloadMyQuotation(22L, session, response));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verify(quotations, never()).findById(anyLong());
        verify(response, never()).getOutputStream();
    }
}
