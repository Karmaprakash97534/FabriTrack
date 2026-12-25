package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerProjectValidationTest {
    private ApiController controller(ProjectRepository projects, WorkerRepository workers, CustomerRepository customers) {
        return new ApiController(mock(EnquiryRepository.class), workers, projects,
                mock(QuotationRepository.class), customers,
                mock(ProjectUpdateRepository.class), mock(PaymentRepository.class));
    }

    private Project validProject() {
        Project p = new Project();
        p.projectName = "  Shed project  ";
        p.customerName = "  Demo Customer  ";
        p.workType = "  Industrial Shed  ";
        return p;
    }

    @Test
    void rejectsNullProjectBodyWithoutRepositoryAccess() {
        ProjectRepository projects = mock(ProjectRepository.class);
        WorkerRepository workers = mock(WorkerRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, workers, customers).addProject(null));

        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(projects, workers, customers);
    }

    @Test
    void rejectsUnsupportedProjectStatusBeforeSaving() {
        ProjectRepository projects = mock(ProjectRepository.class);
        Project input = validProject();
        input.status = "CANCELLED";

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, mock(WorkerRepository.class), mock(CustomerRepository.class)).addProject(input));

        assertEquals(400, error.getStatusCode().value());
        verify(projects, never()).save(any(Project.class));
    }

    @Test
    void rejectsOversizedProjectNotes() {
        ProjectRepository projects = mock(ProjectRepository.class);
        Project input = validProject();
        input.notes = "x".repeat(2001);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, mock(WorkerRepository.class), mock(CustomerRepository.class)).addProject(input));

        assertEquals(400, error.getStatusCode().value());
        verify(projects, never()).save(any(Project.class));
    }

    @Test
    void trimsProjectFieldsAndSetsDefaultStatuses() {
        ProjectRepository projects = mock(ProjectRepository.class);
        when(projects.save(any(Project.class))).thenAnswer(call -> call.getArgument(0));
        Project input = validProject();

        Project saved = controller(projects, mock(WorkerRepository.class), mock(CustomerRepository.class)).addProject(input);

        assertEquals("Shed project", saved.projectName);
        assertEquals("Demo Customer", saved.customerName);
        assertEquals("Industrial Shed", saved.workType);
        assertEquals("PLANNING", saved.status);
        assertEquals("NOT_SCHEDULED", saved.deliveryStatus);
    }

    @Test
    void rejectsInvalidWorkerReferenceBeforeSaving() {
        ProjectRepository projects = mock(ProjectRepository.class);
        WorkerRepository workers = mock(WorkerRepository.class);
        Project input = validProject();
        input.assignedWorkerId = 999L;
        when(workers.existsById(999L)).thenReturn(false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, workers, mock(CustomerRepository.class)).addProject(input));

        assertEquals(400, error.getStatusCode().value());
        verify(projects, never()).save(any(Project.class));
    }

    @Test
    void rejectsNullUpdateBodyBeforeLookingUpProject() {
        ProjectRepository projects = mock(ProjectRepository.class);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, mock(WorkerRepository.class), mock(CustomerRepository.class)).updateProject(5L, null));

        assertEquals(400, error.getStatusCode().value());
        verify(projects, never()).findById(any());
    }

    @Test
    void rejectsInvalidDeliveryStatusOnUpdate() {
        ProjectRepository projects = mock(ProjectRepository.class);
        Project input = validProject();
        input.deliveryStatus = "SHIPPED";
        when(projects.findById(5L)).thenReturn(Optional.of(new Project()));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(projects, mock(WorkerRepository.class), mock(CustomerRepository.class)).updateProject(5L, input));

        assertEquals(400, error.getStatusCode().value());
        verify(projects, never()).save(any(Project.class));
    }
}
