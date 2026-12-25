package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.*;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerQuotationWorkflowTest {
    private ApiController controller(QuotationRepository quotations, CustomerRepository customers) {
        return new ApiController(mock(EnquiryRepository.class), mock(WorkerRepository.class),
            mock(ProjectRepository.class), quotations, customers,
            mock(ProjectUpdateRepository.class), mock(PaymentRepository.class));
    }

    @Test
    void createsQuotationWithServerOwnedIdentityTotalAndDraftStatus() {
        QuotationRepository quotations = mock(QuotationRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        Customer customer = new Customer(); customer.id = 12L; customer.fullName = "Verified Customer";
        when(customers.findById(12L)).thenReturn(Optional.of(customer));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> call.getArgument(0));

        Quotation input = new Quotation();
        input.id = 999L; input.customerId = 12L; input.customerName = "Forged name";
        input.workDescription = "MS gate"; input.quantity = 3;
        input.unitRate = new BigDecimal("125.50");
        input.totalAmount = new BigDecimal("1.00");
        input.status = "draft";

        Quotation saved = controller(quotations, customers).addQuotation(input);

        assertNull(saved.id);
        assertEquals("Verified Customer", saved.customerName);
        assertEquals(new BigDecimal("376.50"), saved.totalAmount);
        assertEquals("DRAFT", saved.status);
        assertNotNull(saved.createdAt);
        verify(quotations).save(input);
    }

    @Test
    void rejectsUnsupportedQuotationStatus() {
        QuotationRepository quotations = mock(QuotationRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        Customer customer = new Customer(); customer.id = 12L; customer.fullName = "Verified Customer";
        when(customers.findById(12L)).thenReturn(Optional.of(customer));

        Quotation input = new Quotation();
        input.customerId = 12L; input.customerName = "Verified Customer";
        input.workDescription = "MS gate"; input.quantity = 1;
        input.unitRate = new BigDecimal("100.00"); input.status = "PAID";

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller(quotations, customers).addQuotation(input));

        assertEquals(400, error.getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsRatesWithMoreThanTwoDecimalPlaces() {
        QuotationRepository quotations = mock(QuotationRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        Quotation input = new Quotation();
        input.customerId = 12L; input.customerName = "Verified Customer";
        input.workDescription = "MS gate"; input.quantity = 1;
        input.unitRate = new BigDecimal("10.999");

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller(quotations, customers).addQuotation(input));

        assertEquals(400, error.getStatusCode().value());
        verify(customers, never()).findById(any());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsNullCreateBodyBeforeCustomerLookup() {
        QuotationRepository quotations = mock(QuotationRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller(quotations, customers).addQuotation(null));

        assertEquals(400, error.getStatusCode().value());
        verify(customers, never()).findById(any());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsNullUpdateBodyBeforeQuotationLookup() {
        QuotationRepository quotations = mock(QuotationRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller(quotations, customers).updateQuotation(44L, null));

        assertEquals(400, error.getStatusCode().value());
        verify(quotations, never()).findById(any());
        verify(customers, never()).findById(any());
    }
}
