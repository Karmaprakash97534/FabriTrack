package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VendorQuotationControllerTest {
    private SupplierRepository suppliers;
    private CustomerRepository customers;
    private EnquiryRepository enquiries;
    private QuotationRepository quotations;
    private VendorQuotationController controller;

    @BeforeEach
    void setUp() {
        suppliers = mock(SupplierRepository.class);
        customers = mock(CustomerRepository.class);
        enquiries = mock(EnquiryRepository.class);
        quotations = mock(QuotationRepository.class);
        controller = new VendorQuotationController(suppliers, customers, enquiries, quotations);
    }

    private VendorQuotationController.VendorQuoteRequest request(Long supplierId, Long customerId, Long enquiryId) {
        return new VendorQuotationController.VendorQuoteRequest(supplierId, customerId, enquiryId,
            "Custom MS gate", "Mild steel", 2, new BigDecimal("1250.50"), 12,
            LocalDate.now().plusDays(10), "Transport included; GST extra");
    }

    private void validRecords() {
        Supplier supplier = new Supplier();
        supplier.id = 3L;
        supplier.companyName = "Verified Steel Works";
        supplier.status = "VERIFIED";
        supplier.active = true;
        Customer customer = new Customer();
        customer.id = 7L;
        customer.fullName = "Buyer Account";
        Enquiry enquiry = new Enquiry();
        enquiry.id = 9L;
        enquiry.customerId = 7L;
        when(suppliers.findById(3L)).thenReturn(Optional.of(supplier));
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
        when(enquiries.findById(9L)).thenReturn(Optional.of(enquiry));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> {
            Quotation quote = call.getArgument(0);
            quote.id = 44L;
            return quote;
        });
    }

    @Test
    void createsDraftOfferWithVerifiedSupplierAndServerCalculatedTotal() {
        validRecords();
        Quotation quote = controller.create(request(3L, 7L, 9L));
        assertEquals(44L, quote.id);
        assertEquals("Verified Steel Works", quote.supplierName);
        assertEquals("Buyer Account", quote.customerName);
        assertEquals("DRAFT", quote.status);
        assertEquals(new BigDecimal("2501.00"), quote.totalAmount);
        assertEquals(12, quote.leadTimeDays);
        assertEquals(9L, quote.enquiryId);
        verify(quotations).save(any(Quotation.class));
    }

    @Test
    void rejectsUnverifiedOrInactiveSupplier() {
        Supplier supplier = new Supplier();
        supplier.id = 3L;
        supplier.status = "PENDING";
        supplier.active = false;
        when(suppliers.findById(3L)).thenReturn(Optional.of(supplier));
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.create(request(3L, 7L, 9L)));
        assertEquals(409, error.getStatusCode().value());
        verifyNoInteractions(customers, enquiries, quotations);
    }

    @Test
    void rejectsEnquiryThatBelongsToAnotherCustomer() {
        validRecords();
        Enquiry enquiry = new Enquiry();
        enquiry.id = 9L;
        enquiry.customerId = 99L;
        when(enquiries.findById(9L)).thenReturn(Optional.of(enquiry));
        var error = assertThrows(ResponseStatusException.class,
            () -> controller.create(request(3L, 7L, 9L)));
        assertEquals(400, error.getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsInvalidLeadTimeAndPastValidityDate() {
        validRecords();
        var invalidLead = new VendorQuotationController.VendorQuoteRequest(3L, 7L, 9L,
            "Gate", "MS", 1, BigDecimal.ONE, -1, LocalDate.now().plusDays(1), null);
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> controller.create(invalidLead)).getStatusCode().value());

        var expired = new VendorQuotationController.VendorQuoteRequest(3L, 7L, 9L,
            "Gate", "MS", 1, BigDecimal.ONE, 2, LocalDate.now().minusDays(1), null);
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> controller.create(expired)).getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }
}
