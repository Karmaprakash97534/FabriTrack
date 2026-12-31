package in.fabritrack.controller;

import in.fabritrack.model.WorkshopProfile;
import in.fabritrack.repo.WorkshopProfileRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkshopDirectoryControllerTest {
    private WorkshopProfileRepository repository;
    private WorkshopDirectoryController controller;

    @BeforeEach
    void setUp() {
        repository = mock(WorkshopProfileRepository.class);
        controller = new WorkshopDirectoryController(repository);
    }

    @Test
    void publicDirectoryQueriesOnlyVerifiedAndActiveWorkshops() {
        WorkshopProfile verified = new WorkshopProfile();
        verified.id = 7L;
        verified.businessName = "Hyderabad Steel Works";
        verified.tradeCategories = "Steel fabrication";
        verified.city = "Hyderabad";
        verified.state = "Telangana";
        verified.verificationStatus = "VERIFIED";
        verified.active = true;
        when(repository.findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED"))
            .thenReturn(List.of(verified));

        List<WorkshopDirectoryController.PublicWorkshop> result =
            controller.publicWorkshops("steel", "hyderabad");

        assertEquals(1, result.size());
        assertEquals("Hyderabad Steel Works", result.get(0).businessName());
        verify(repository).findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED");
    }

    @Test
    void matchingRanksCategoryAndCityAndUsesOnlyVerifiedActiveRepositoryQuery() {
        WorkshopProfile best = new WorkshopProfile();
        best.id = 1L; best.businessName = "Hyderabad Steel Works";
        best.tradeCategories = "Steel fabrication"; best.city = "Hyderabad";
        best.state = "Telangana"; best.description = "Custom railing welding";
        WorkshopProfile other = new WorkshopProfile();
        other.id = 2L; other.businessName = "Pune Metal Shop";
        other.tradeCategories = "Metal fabrication"; other.city = "Pune";
        other.state = "Maharashtra"; other.description = "General metal work";
        when(repository.findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED"))
            .thenReturn(List.of(other, best));

        List<WorkshopDirectoryController.WorkshopMatch> result = controller.matchWorkshops(
            new WorkshopDirectoryController.MatchRequest("Steel fabrication", "Hyderabad", "custom railing welding"));

        assertEquals(2, result.size());
        assertEquals("Hyderabad Steel Works", result.get(0).workshop().businessName());
        assertEquals(100, result.get(0).matchScore());
        assertTrue(result.get(0).matchReasons().contains("City matches"));
        verify(repository).findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc("VERIFIED");
    }

    @Test
    void matchingRejectsEmptyCriteriaWithoutQueryingRepository() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.matchWorkshops(new WorkshopDirectoryController.MatchRequest(" ", null, null)));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void newWorkshopAlwaysStartsPendingAndInactive() {
        when(repository.save(any(WorkshopProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
        WorkshopProfile result = controller.create(new WorkshopDirectoryController.WorkshopRequest(
            "Workshop A", "Steel fabrication", "Hyderabad", "Telangana", "Custom work", "https://example.com"));

        assertEquals("PENDING", result.verificationStatus);
        assertFalse(result.active);
    }

    @Test
    void invalidWebsiteIsRejected() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.create(new WorkshopDirectoryController.WorkshopRequest(
                "Workshop A", "Steel fabrication", "Hyderabad", "Telangana", null, "javascript:alert(1)")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void rejectedWorkshopCannotBePubliclyActivated() {
        WorkshopProfile workshop = new WorkshopProfile();
        workshop.id = 4L;
        when(repository.findById(4L)).thenReturn(Optional.of(workshop));
        when(repository.save(any(WorkshopProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkshopProfile result = controller.verify(4L, Map.of("status", "REJECTED"));

        assertEquals("REJECTED", result.verificationStatus);
        assertFalse(result.active);
    }

    @Test
    void unknownVerificationStatusIsRejected() {
        WorkshopProfile workshop = new WorkshopProfile();
        when(repository.findById(4L)).thenReturn(Optional.of(workshop));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.verify(4L, Map.of("status", "APPROVED")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(repository, never()).save(any());
    }
}
