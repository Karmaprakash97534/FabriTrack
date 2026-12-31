package in.fabritrack.controller;

import in.fabritrack.model.SalesLead;
import in.fabritrack.repo.SalesLeadRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SalesLeadControllerTest {
    @Test
    void createsLeadWithNormalizedEmailAndSafeDefaults() {
        SalesLeadRepository repository = mock(SalesLeadRepository.class);
        SalesLeadController controller = new SalesLeadController(repository);
        var input = new SalesLeadController.LeadInput(
            "Northstar Textiles", "Asha Rao", " SALES@NORTHSTAR.IN ",
            "9876543210", "Indore", "Textile", "OUTBOUND_EMAIL",
            "Prakash", null, null, "Interested in inventory", null
        );
        when(repository.save(any(SalesLead.class))).thenAnswer(call -> call.getArgument(0));

        SalesLead saved = controller.create(input);

        assertNull(saved.id);
        assertEquals("sales@northstar.in", saved.businessEmail);
        assertEquals("NEW", saved.status);
        assertEquals("OUTBOUND_EMAIL", saved.source);
        assertNotNull(saved.createdAt);
        verify(repository).save(saved);
    }

    @Test
    void rejectsInvalidEmailAndRequiresLostReason() {
        SalesLeadRepository repository = mock(SalesLeadRepository.class);
        SalesLeadController controller = new SalesLeadController(repository);
        var invalidEmail = new SalesLeadController.LeadInput(
            "Northstar", "Asha", "not-an-email", null, null, null,
            null, null, null, null, null, null
        );
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.create(invalidEmail));

        var noLostReason = new SalesLeadController.LeadInput(
            "Northstar", "Asha", "asha@northstar.in", null, null, null,
            null, null, "LOST", null, null, null
        );
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.create(noLostReason));
        verifyNoInteractions(repository);
    }

    @Test
    void filtersLeadsByStatusAndSearchTerm() {
        SalesLeadRepository repository = mock(SalesLeadRepository.class);
        SalesLeadController controller = new SalesLeadController(repository);
        SalesLead matching = new SalesLead();
        matching.companyName = "Northstar Textiles";
        matching.contactName = "Asha";
        matching.businessEmail = "asha@northstar.in";
        matching.status = "QUALIFIED";
        matching.updatedAt = java.time.LocalDateTime.now();
        SalesLead other = new SalesLead();
        other.companyName = "Other Works";
        other.contactName = "Ravi";
        other.businessEmail = "ravi@other.in";
        other.status = "NEW";
        other.updatedAt = java.time.LocalDateTime.now();
        when(repository.findAll()).thenReturn(List.of(matching, other));

        List<SalesLead> result = controller.list("northstar", "QUALIFIED");

        assertEquals(1, result.size());
        assertSame(matching, result.get(0));
    }

    @Test
    void lostStatusRequiresReasonAndPersistsStatus() {
        SalesLeadRepository repository = mock(SalesLeadRepository.class);
        SalesLeadController controller = new SalesLeadController(repository);
        SalesLead lead = new SalesLead();
        lead.id = 7L;
        when(repository.findById(7L)).thenReturn(Optional.of(lead));
        when(repository.save(any(SalesLead.class))).thenAnswer(call -> call.getArgument(0));

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> controller.updateStatus(7L, new SalesLeadController.StatusInput("LOST", " ")));

        SalesLead saved = controller.updateStatus(7L,
            new SalesLeadController.StatusInput("LOST", "Budget unavailable"));
        assertEquals("LOST", saved.status);
        assertEquals("Budget unavailable", saved.lostReason);
    }
}
