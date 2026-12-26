package in.fabritrack.controller;

import in.fabritrack.model.Supplier;
import in.fabritrack.repo.SupplierRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
        @Size(max = 120) String contactName,
        @Size(max = 20) String phone,
        @Email @Size(max = 160) String email,
        @Size(max = 15) String gstin,
        @Size(max = 300) String address
    ) {}

    @GetMapping
    public List<Supplier> list() {
        return suppliers.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Supplier create(@Valid @RequestBody SupplierRequest request) {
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
        return suppliers.save(supplier);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
