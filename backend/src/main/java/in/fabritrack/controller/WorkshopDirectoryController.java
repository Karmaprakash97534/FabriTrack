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

    public record MatchRequest(@Size(max = 120) String category, @Size(max = 100) String city, @Size(max = 1000) String requirements) {}
    public record WorkshopMatch(PublicWorkshop workshop, int matchScore, List<String> matchReasons) {}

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

    /**
     * Transparent deterministic relevance ranking. Candidate records are sourced only
     * from the verified + active repository query; score is not an AI confidence value.
     */
    @PostMapping("/api/public/workshops/match")
    public List<WorkshopMatch> matchWorkshops(@Valid @RequestBody MatchRequest request) {
        if (request == null || blank(request.category()) && blank(request.city()) && blank(request.requirements())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide category, city or requirements");
        }
        return workshops.findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED").stream()
            .map(w -> {
                int score = 0;
                List<String> reasons = new java.util.ArrayList<>();
                if (!blank(request.category()) && w.tradeCategories.toLowerCase(Locale.ROOT)
                        .contains(request.category().trim().toLowerCase(Locale.ROOT))) {
                    score += 50; reasons.add("Trade category matches");
                }
                if (!blank(request.city()) && w.city.equalsIgnoreCase(request.city().trim())) {
                    score += 35; reasons.add("City matches");
                }
                java.util.Set<String> requested = tokens(request.requirements());
                java.util.Set<String> available = tokens(w.tradeCategories + " " + (w.description == null ? "" : w.description));
                long overlap = requested.stream().filter(available::contains).count();
                if (overlap > 0) {
                    score += (int) Math.min(15, Math.round(15.0 * overlap / requested.size()));
                    reasons.add("Requirement keywords match");
                }
                PublicWorkshop dto = new PublicWorkshop(w.id, w.businessName, w.tradeCategories, w.city, w.state, w.description, w.website);
                return new WorkshopMatch(dto, Math.min(100, score), List.copyOf(reasons));
            })
            .filter(match -> match.matchScore() > 0)
            .sorted(java.util.Comparator.comparingInt(WorkshopMatch::matchScore).reversed()
                .thenComparing(match -> match.workshop().businessName(), String.CASE_INSENSITIVE_ORDER))
            .limit(5).toList();
    }

    private static java.util.Set<String> tokens(String value) {
        if (blank(value)) return java.util.Set.of();
        return java.util.Arrays.stream(value.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            .filter(token -> token.length() > 2).collect(java.util.stream.Collectors.toSet());
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }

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
