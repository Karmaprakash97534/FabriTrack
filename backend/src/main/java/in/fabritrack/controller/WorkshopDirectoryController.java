package in.fabritrack.controller;

import in.fabritrack.model.WorkshopProfile;
import in.fabritrack.repo.WorkshopProfileRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class WorkshopDirectoryController {
    private final WorkshopProfileRepository workshops;

    public WorkshopDirectoryController(WorkshopProfileRepository workshops) {
        this.workshops = workshops;
    }

    public record WorkshopRequest(
        @NotBlank @Size(max = 160) String businessName,
        @NotBlank @Size(max = 300) String tradeCategories,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @Size(max = 1000) String description,
        @Size(max = 200) String website
    ) {}

    public record PublicWorkshop(
        Long id, String businessName, String tradeCategories, String city,
        String state, String description, String website
    ) {}

    @GetMapping("/api/public/workshops")
    public List<PublicWorkshop> publicWorkshops(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city) {
        return workshops.findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED")
            .stream()
            .filter(w -> category == null || category.isBlank()
                || w.tradeCategories.toLowerCase(Locale.ROOT).contains(category.trim().toLowerCase(Locale.ROOT)))
            .filter(w -> city == null || city.isBlank()
                || w.city.equalsIgnoreCase(city.trim()))
            .map(w -> new PublicWorkshop(w.id, w.businessName, w.tradeCategories,
                w.city, w.state, w.description, w.website))
            .toList();
    }

    @PostMapping("/api/workshops")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkshopProfile create(@Valid @RequestBody WorkshopRequest request) {
        WorkshopProfile w = new WorkshopProfile();
        w.businessName = request.businessName().trim();
        w.tradeCategories = request.tradeCategories().trim();
        w.city = request.city().trim();
        w.state = request.state().trim();
        w.description = clean(request.description());
        w.website = cleanWebsite(request.website());
        w.verificationStatus = "PENDING";
        w.active = false;
        return workshops.save(w);
    }

    @PutMapping("/api/workshops/{id}/verification")
    public WorkshopProfile verify(@PathVariable Long id, @RequestBody Map<String, String> body) {
        WorkshopProfile w = workshops.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workshop not found"));
        String status = body == null ? null : body.get("status");
        if (status == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification status is required");
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("PENDING", "VERIFIED", "REJECTED").contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be PENDING, VERIFIED or REJECTED");
        }
        w.verificationStatus = normalized;
        w.active = "VERIFIED".equals(normalized);
        w.updatedAt = LocalDateTime.now();
        return workshops.save(w);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String cleanWebsite(String value) {
        String website = clean(value);
        if (website != null && !(website.startsWith("https://") || website.startsWith("http://"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Website must start with http:// or https://");
        }
        return website;
    }
}
