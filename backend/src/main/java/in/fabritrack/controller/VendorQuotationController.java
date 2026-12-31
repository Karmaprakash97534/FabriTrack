package in.fabritrack.controller;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Enquiry;
import in.fabritrack.model.Quotation;
import in.fabritrack.model.Supplier;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.EnquiryRepository;
import in.fabritrack.repo.QuotationRepository;
import in.fabritrack.repo.SupplierRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/vendor-quotations")
public class VendorQuotationController {
    private final SupplierRepository suppliers;
    private final CustomerRepository customers;
    private final EnquiryRepository enquiries;
    private final QuotationRepository quotations;

    public VendorQuotationController(SupplierRepository suppliers, CustomerRepository customers,
            EnquiryRepository enquiries, QuotationRepository quotations) {
        this.suppliers = suppliers;
        this.customers = customers;
        this.enquiries = enquiries;
        this.quotations = quotations;
    }

    public record VendorQuoteRequest(
        @NotNull Long supplierId,
        @NotNull Long customerId,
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
    @ResponseStatus(HttpStatus.CREATED)
    public Quotation create(@Valid @RequestBody VendorQuoteRequest request) {
        Supplier supplier = suppliers.findById(request.supplierId())
            .filter(s -> s.active && "VERIFIED".equalsIgnoreCase(s.status))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                "Only verified and active suppliers can be selected for a vendor quotation"));

        Customer customer = customers.findById(request.customerId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer not found"));

        Enquiry enquiry = enquiries.findById(request.enquiryId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enquiry not found"));
        if (enquiry.customerId == null || !enquiry.customerId.equals(customer.id)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "The selected enquiry is not linked to this customer account");
        }

        if (request.quantity() < 1 || request.quantity() > 10000
                || request.unitRate().compareTo(BigDecimal.ZERO) < 0
                || request.unitRate().precision() > 12 || request.unitRate().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Quantity must be 1–10000 and unit rate must be non-negative with at most two decimal places");
        }
        if (request.leadTimeDays() < 0 || request.leadTimeDays() > 3650) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lead time must be between 0 and 3650 days");
        }
        if (request.validUntil() != null && request.validUntil().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quotation validity date cannot be in the past");
        }

        Quotation quote = new Quotation();
        quote.customerId = customer.id;
        quote.customerName = customer.fullName;
        quote.enquiryId = enquiry.id;
        quote.supplierId = supplier.id;
        quote.supplierName = supplier.companyName;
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
        return quotations.save(quote);
    }
}
