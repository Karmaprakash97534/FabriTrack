package in.fabritrack.controller;

import in.fabritrack.repo.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiControllerProjectDeletionTest {
    @Test
    void refusesToDeleteProjectThatParticipatesInDependencies() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.existsById(42L)).thenReturn(true);
        when(dependencies.existsByProjectIdOrDependsOnProjectId(42L, 42L)).thenReturn(true);

        ApiController controller = new ApiController(
            mock(EnquiryRepository.class), mock(WorkerRepository.class), projects,
            mock(QuotationRepository.class), mock(CustomerRepository.class),
            mock(ProjectUpdateRepository.class), mock(PaymentRepository.class), dependencies);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.deleteProject(42L));

        assertEquals(409, error.getStatusCode().value());
        verify(projects, never()).deleteById(42L);
    }

    @Test
    void deletesProjectWhenItHasNoDependencyLinks() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.existsById(42L)).thenReturn(true);
        when(dependencies.existsByProjectIdOrDependsOnProjectId(42L, 42L)).thenReturn(false);

        ApiController controller = new ApiController(
            mock(EnquiryRepository.class), mock(WorkerRepository.class), projects,
            mock(QuotationRepository.class), mock(CustomerRepository.class),
            mock(ProjectUpdateRepository.class), mock(PaymentRepository.class), dependencies);

        assertDoesNotThrow(() -> controller.deleteProject(42L));
        verify(projects).deleteById(42L);
    }
}
