package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Enquiry;
import in.fabritrack.model.Quotation;
import in.fabritrack.model.Supplier;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryAssignmentRepository;
import in.fabritrack.repo.EnquiryRepository;
import in.fabritrack.repo.QuotationRepository;
import in.fabritrack.repo.SupplierRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Vendor self-service quotation submission. Identity and customer ownership are server-derived. */
@RestController
@RequestMapping("/api/vendor/quotations")
public class VendorSelfServiceQuotationController {
    private final SupplierRepository suppliers;
    private final EnquiryAssignmentRepository assignments;
    private final EnquiryRepository enquiries;
    private final CustomerRepository customers;
    private final QuotationRepository quotations;

    public VendorSelfServiceQuotationController(SupplierRepository suppliers,
            EnquiryAssignmentRepository assignments, EnquiryRepository enquiries,
            CustomerRepository customers, QuotationRepository quotations) {
        this.suppliers = suppliers;
        this.assignments = assignments;
        this.enquiries = enquiries;
        this.customers = customers;
        this.quotations = quotations;
    }

    public record Submission(
        @NotNull Long enquiryId,
        @NotBlank @Size(max = 500) String workDescription,
        @Size(max = 80) String material,
        @NotNull Integer quantity,
        @NotNull BigDecimal unitRate,
        @NotNull Integer leadTimeDays,
        LocalDate validUntil,
        @Size(max = 1200) String terms
    ) {}

    @PostMapping
    @Transactional
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> submit(@Valid @RequestBody Submission request, HttpSession session) {
        Supplier vendor = VendorAuthController.currentVendor(session, suppliers);
        assignments.findAssignedForUpdate(
                request.enquiryId(), vendor.id, "ASSIGNED")
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Assigned enquiry not found"));

        Enquiry enquiry = enquiries.findById(request.enquiryId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enquiry not found"));
        if (enquiry.customerId == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This enquiry is not linked to a registered customer account");
        }
        Customer customer = customers.findById(enquiry.customerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                "The enquiry customer account is unavailable"));

        if (request.quantity() < 1 || request.quantity() > 10000
                || request.unitRate().compareTo(BigDecimal.ZERO) < 0
                || request.unitRate().precision() > 12 || request.unitRate().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Quantity must be 1–10000 and unit rate must be non-negative with at most two decimal places");
        }
        if (request.leadTimeDays() < 0 || request.leadTimeDays() > 3650) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Lead time must be between 0 and 3650 days");
        }
        if (request.validUntil() != null && request.validUntil().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Quotation validity date cannot be in the past");
        }
        if (quotations.existsByEnquiryIdAndSupplierIdAndStatusIn(
                enquiry.id, vendor.id, List.of("DRAFT", "SENT", "APPROVED"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "A quotation has already been submitted for this enquiry");
        }

        Quotation quote = new Quotation();
        quote.customerId = customer.id;
        quote.customerName = customer.fullName;
        quote.enquiryId = enquiry.id;
        quote.supplierId = vendor.id;
        quote.supplierName = vendor.companyName;
        quote.workDescription = request.workDescription().trim();
        quote.material = request.material() == null || request.material().isBlank()
            ? null : request.material().trim();
        quote.quantity = request.quantity();
        quote.unitRate = request.unitRate().setScale(2, RoundingMode.HALF_UP);
        quote.totalAmount = quote.unitRate.multiply(BigDecimal.valueOf(quote.quantity))
            .setScale(2, RoundingMode.HALF_UP);
        quote.leadTimeDays = request.leadTimeDays();
        quote.validUntil = request.validUntil();
        quote.terms = request.terms() == null || request.terms().isBlank()
            ? null : request.terms().trim();
        quote.status = "DRAFT";
        quote.createdAt = LocalDateTime.now();
        Quotation saved = quotations.save(quote);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", saved.id);
        response.put("enquiryId", saved.enquiryId);
        response.put("status", saved.status);
        response.put("quantity", saved.quantity);
        response.put("unitRate", saved.unitRate);
        response.put("totalAmount", saved.totalAmount);
        response.put("leadTimeDays", saved.leadTimeDays);
        response.put("validUntil", saved.validUntil);
        response.put("message", "Quotation submitted for administrator review");
        return response;
    }
}