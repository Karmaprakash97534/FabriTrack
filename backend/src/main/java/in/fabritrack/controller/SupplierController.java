package in.fabritrack.controller;

import in.fabritrack.model.Supplier;
import in.fabritrack.repo.SupplierRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {
    private final SupplierRepository suppliers;

    public SupplierController(SupplierRepository suppliers) {
        this.suppliers = suppliers;
    }

    public record SupplierRequest(
        @NotBlank @Size(max = 160) String companyName,
        @NotBlank @Size(max = 120) String contactName,
        @NotBlank @Pattern(regexp = "^[+0-9() -]{7,20}$") String phone,
        @Email @Size(max = 160) String email,
        @Size(max = 15) String gstin,
        @NotBlank @Size(max = 300) String address,
        @NotBlank @Size(max = 300) String specialities,
        @Size(max = 1000) String workshopDetails
    ) {}

    public record SupplierSubmission(Long id, String companyName, String status, LocalDateTime createdAt) {}
    public record VerificationRequest(@NotBlank String status) {}

    /** Public registration always creates a pending, inactive supplier. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierSubmission create(@Valid @RequestBody SupplierRequest request) {
        String gstin = clean(request.gstin());
        if (gstin != null && suppliers.existsByGstinIgnoreCase(gstin)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A supplier with this GSTIN already exists");
        }
        Supplier supplier = new Supplier();
        supplier.companyName = request.companyName().trim();
        supplier.contactName = clean(request.contactName());
        supplier.phone = clean(request.phone());
        supplier.email = clean(request.email());
        supplier.gstin = gstin == null ? null : gstin.toUpperCase(Locale.ROOT);
        supplier.address = clean(request.address());
        supplier.specialities = clean(request.specialities());
        supplier.workshopDetails = clean(request.workshopDetails());
        supplier.status = "PENDING";
        supplier.active = false;
        supplier.createdAt = LocalDateTime.now();
        Supplier saved = suppliers.save(supplier);
        return new SupplierSubmission(saved.id, saved.companyName, saved.status, saved.createdAt);
    }

    /** Administrative listing; the API security configuration protects this route. */
    @GetMapping
    public List<Supplier> list() {
        return suppliers.findAll();
    }

    /** Only an administrator may verify or reject a supplier. */
    @PutMapping("/{id}/verification")
    public Supplier verify(@PathVariable Long id, @Valid @RequestBody VerificationRequest request) {
        String status = request.status().trim().toUpperCase(Locale.ROOT);
        if (!status.equals("VERIFIED") && !status.equals("REJECTED") && !status.equals("PENDING")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be PENDING, VERIFIED or REJECTED");
        }
        Supplier supplier = suppliers.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found"));
        supplier.status = status;
        supplier.active = "VERIFIED".equals(status);
        supplier.reviewedAt = LocalDateTime.now();
        return suppliers.save(supplier);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
