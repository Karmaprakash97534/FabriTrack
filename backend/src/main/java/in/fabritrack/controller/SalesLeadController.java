package in.fabritrack.controller;

import in.fabritrack.model.SalesLead;
import in.fabritrack.repo.SalesLeadRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sales/leads")
public class SalesLeadController {
    private static final Set<String> STATUSES = Set.of(
        "NEW", "CONTACTED", "QUALIFIED", "DEMO_SCHEDULED",
        "DEMO_COMPLETED", "PROPOSAL_SENT", "WON", "LOST"
    );
    private static final Set<String> SOURCES = Set.of(
        "WEBSITE", "REFERRAL", "OUTBOUND_EMAIL", "EVENT", "OTHER"
    );

    private final SalesLeadRepository leads;

    public SalesLeadController(SalesLeadRepository leads) {
        this.leads = leads;
    }

    public record LeadInput(
        String companyName, String contactName, String businessEmail,
        String phone, String city, String industry, String source,
        String owner, String status, LocalDate nextFollowUpDate,
        String notes, String lostReason
    ) {}

    @GetMapping
    public List<SalesLead> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status) {
        String term = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String stage = status == null || status.isBlank() ? null : normalize(status);
        if (stage != null && !STATUSES.contains(stage)) {
            throw bad("Unknown lead status");
        }
        return leads.findAll().stream()
            .filter(lead -> stage == null || stage.equals(lead.status))
            .filter(lead -> term.isEmpty()
                || contains(lead.companyName, term)
                || contains(lead.contactName, term)
                || contains(lead.businessEmail, term)
                || contains(lead.city, term))
            .sorted((a, b) -> b.updatedAt.compareTo(a.updatedAt))
            .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalesLead create(@RequestBody LeadInput input) {
        validate(input);
        SalesLead lead = new SalesLead();
        copy(input, lead);
        lead.id = null;
        lead.createdAt = LocalDateTime.now();
        lead.updatedAt = lead.createdAt;
        return leads.save(lead);
    }

    @PutMapping("/{id}")
    public SalesLead update(@PathVariable Long id, @RequestBody LeadInput input) {
        validate(input);
        SalesLead lead = leads.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found"));
        copy(input, lead);
        lead.updatedAt = LocalDateTime.now();
        return leads.save(lead);
    }

    @PatchMapping("/{id}/status")
    public SalesLead updateStatus(@PathVariable Long id, @RequestBody StatusInput input) {
        if (input == null || input.status() == null) throw bad("Lead status is required");
        String status = normalize(input.status());
        if (!STATUSES.contains(status)) throw bad("Unknown lead status");
        SalesLead lead = leads.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found"));
        if ("LOST".equals(status) && blank(input.lostReason())) {
            throw bad("A reason is required when a lead is marked LOST");
        }
        lead.status = status;
        lead.lostReason = "LOST".equals(status) ? clean(input.lostReason()) : null;
        lead.updatedAt = LocalDateTime.now();
        return leads.save(lead);
    }

    public record StatusInput(String status, String lostReason) {}

    private void validate(LeadInput input) {
        if (input == null || blank(input.companyName()) || blank(input.contactName())
                || blank(input.businessEmail())) throw bad("Company, contact name and business email are required");
        if (tooLong(input.companyName(),160) || tooLong(input.contactName(),120)
                || tooLong(input.businessEmail(),180) || tooLong(input.phone(),25)
                || tooLong(input.city(),100) || tooLong(input.industry(),100)
                || tooLong(input.owner(),120) || tooLong(input.notes(),1000)
                || tooLong(input.lostReason(),500)) throw bad("One or more fields exceed the allowed length");
        if (!input.businessEmail().trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw bad("Enter a valid business email address");
        }
        String source = input.source() == null ? "OTHER" : normalize(input.source());
        if (!SOURCES.contains(source)) throw bad("Unknown lead source");
        String status = input.status() == null ? "NEW" : normalize(input.status());
        if (!STATUSES.contains(status)) throw bad("Unknown lead status");
        if ("LOST".equals(status) && blank(input.lostReason())) throw bad("A reason is required for a LOST lead");
    }

    private void copy(LeadInput input, SalesLead lead) {
        lead.companyName = clean(input.companyName());
        lead.contactName = clean(input.contactName());
        lead.businessEmail = clean(input.businessEmail()).toLowerCase(Locale.ROOT);
        lead.phone = clean(input.phone());
        lead.city = clean(input.city());
        lead.industry = clean(input.industry());
        lead.source = input.source() == null ? "OTHER" : normalize(input.source());
        lead.owner = clean(input.owner());
        lead.status = input.status() == null ? "NEW" : normalize(input.status());
        lead.nextFollowUpDate = input.nextFollowUpDate();
        lead.notes = clean(input.notes());
        lead.lostReason = "LOST".equals(lead.status) ? clean(input.lostReason()) : null;
    }

    private static String normalize(String value) { return value.trim().toUpperCase(Locale.ROOT); }
    private static String clean(String value) { return value == null ? null : value.trim(); }
    private static boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private static boolean tooLong(String value, int max) { return value != null && value.length() > max; }
    private static boolean contains(String value, String term) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(term);
    }
    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
