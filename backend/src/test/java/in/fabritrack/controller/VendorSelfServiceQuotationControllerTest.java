package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VendorSelfServiceQuotationControllerTest {
    private SupplierRepository suppliers;
    private EnquiryAssignmentRepository assignments;
    private EnquiryRepository enquiries;
    private CustomerRepository customers;
    private QuotationRepository quotations;
    private VendorSelfServiceQuotationController controller;
    private HttpSession session;

    @BeforeEach
    void setUp() {
        suppliers = mock(SupplierRepository.class);
        assignments = mock(EnquiryAssignmentRepository.class);
        enquiries = mock(EnquiryRepository.class);
        customers = mock(CustomerRepository.class);
        quotations = mock(QuotationRepository.class);
        controller = new VendorSelfServiceQuotationController(
            suppliers, assignments, enquiries, customers, quotations);
        session = mock(HttpSession.class);
        when(session.getAttribute(VendorAuthController.SESSION_VENDOR_ID)).thenReturn(17L);
        Supplier vendor = new Supplier();
        vendor.id = 17L;
        vendor.companyName = "Verified Fabricators";
        vendor.status = "VERIFIED";
        vendor.active = true;
        vendor.accountPasswordHash = "bcrypt-hash";
        when(suppliers.findById(17L)).thenReturn(Optional.of(vendor));
        when(assignments.findByEnquiryIdAndSupplierIdAndStatus(42L, 17L, "ASSIGNED"))
            .thenReturn(Optional.of(new EnquiryAssignment()));
        Enquiry enquiry = new Enquiry();
        enquiry.id = 42L;
        enquiry.customerId = 9L;
        when(enquiries.findById(42L)).thenReturn(Optional.of(enquiry));
        Customer customer = new Customer();
        customer.id = 9L;
        customer.fullName = "Buyer Account";
        when(customers.findById(9L)).thenReturn(Optional.of(customer));
        when(quotations.save(any(Quotation.class))).thenAnswer(call -> {
            Quotation q = call.getArgument(0);
            q.id = 71L;
            return q;
        });
    }

    private VendorSelfServiceQuotationController.Submission request() {
        return new VendorSelfServiceQuotationController.Submission(
            42L, "Custom MS gate", "Mild steel", 2, new BigDecimal("1250.50"),
            12, LocalDate.now().plusDays(10), "Transport included; GST extra");
    }

    @Test
    void submitsDraftForSessionVendorAndCalculatesTotalOnServer() {
        var result = controller.submit(request(), session);
        assertEquals(71L, result.get("id"));
        assertEquals("DRAFT", result.get("status"));
        assertEquals(new BigDecimal("2501.00"), result.get("totalAmount"));
        verify(quotations).save(argThat(q -> q.supplierId.equals(17L)
            && q.customerId.equals(9L) && q.enquiryId.equals(42L)
            && q.totalAmount.equals(new BigDecimal("2501.00"))));
    }

    @Test
    void rejectsUnauthenticatedVendor() {
        when(session.getAttribute(VendorAuthController.SESSION_VENDOR_ID)).thenReturn(null);
        assertEquals(401, assertThrows(ResponseStatusException.class,
            () -> controller.submit(request(), session)).getStatusCode().value());
        verifyNoInteractions(assignments, enquiries, customers, quotations);
    }

    @Test
    void rejectsUnassignedVendorBeforeReadingEnquiry() {
        when(assignments.findByEnquiryIdAndSupplierIdAndStatus(42L, 17L, "ASSIGNED"))
            .thenReturn(Optional.empty());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> controller.submit(request(), session)).getStatusCode().value());
        verifyNoInteractions(enquiries, customers, quotations);
    }

    @Test
    void rejectsDuplicateActiveVendorQuotation() {
        when(quotations.existsByEnquiryIdAndSupplierIdAndStatusIn(
            42L, 17L, java.util.List.of("DRAFT", "SENT", "APPROVED"))).thenReturn(true);
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> controller.submit(request(), session)).getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsInvalidCommercialValues() {
        var invalid = new VendorSelfServiceQuotationController.Submission(
            42L, "Gate", "MS", 0, BigDecimal.ONE, 4, LocalDate.now().plusDays(1), null);
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> controller.submit(invalid, session)).getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }

    @Test
    void rejectsEnquiryWithoutRegisteredCustomerAccount() {
        Enquiry enquiry = new Enquiry();
        enquiry.id = 42L;
        enquiry.customerId = null;
        when(enquiries.findById(42L)).thenReturn(Optional.of(enquiry));
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> controller.submit(request(), session)).getStatusCode().value());
        verify(quotations, never()).save(any(Quotation.class));
    }
}