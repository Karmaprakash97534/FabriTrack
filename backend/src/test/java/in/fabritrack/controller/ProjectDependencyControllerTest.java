package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDependency;
import in.fabritrack.repo.ProjectDependencyRepository;
import in.fabritrack.repo.ProjectRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectDependencyControllerTest {
    private Project project(long id, String name) {
        Project project = new Project();
        project.id = id;
        project.projectName = name;
        project.status = "PLANNING";
        return project;
    }

    @Test void addsPrerequisiteAndReturnsTopologicalExecutionOrder() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        Project cutting = project(1, "Cutting");
        Project welding = project(2, "Welding");
        Project painting = project(3, "Painting");
        when(projects.findById(1L)).thenReturn(Optional.of(cutting));
        when(projects.findById(2L)).thenReturn(Optional.of(welding));
        when(projects.findById(3L)).thenReturn(Optional.of(painting));
        when(projects.findAll()).thenReturn(List.of(painting, welding, cutting));
        org.mockito.Mockito.doReturn(List.of()).doReturn(List.of(
            edge(2, 1), edge(3, 2))).when(dependencies).findAllByOrderByIdAsc();
        when(dependencies.existsByProjectIdAndDependsOnProjectId(2L, 1L)).thenReturn(false);

        ProjectDependencyController controller = new ProjectDependencyController(projects, dependencies);
        var added = controller.addDependency(2L, java.util.Map.of("dependsOnProjectId", 1L));
        assertEquals("Cutting", added.get("dependsOnProjectName"));
        verify(dependencies).save(argThat(edge -> edge.projectId.equals(2L) && edge.dependsOnProjectId.equals(1L)));

        var order = controller.dependencyOrder();
        @SuppressWarnings("unchecked")
        List<java.util.Map<String, Object>> rows =
            (List<java.util.Map<String, Object>>) order.get("executionOrder");
        assertEquals(List.of(1L, 2L, 3L), rows.stream().map(row -> row.get("projectId")).toList());
        assertEquals("KAHN_TOPOLOGICAL_SORT", order.get("algorithm"));
    }

    @Test void rejectsSelfDependency() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.findById(1L)).thenReturn(Optional.of(project(1, "Cutting")));
        ProjectDependencyController controller = new ProjectDependencyController(projects, dependencies);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.addDependency(1L, java.util.Map.of("dependsOnProjectId", 1L)));
        assertEquals(400, error.getStatusCode().value());
        verify(dependencies, never()).save(any());
    }

    @Test void rejectsDependencyThatWouldCreateCycle() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.findById(1L)).thenReturn(Optional.of(project(1, "Cutting")));
        when(projects.findById(2L)).thenReturn(Optional.of(project(2, "Welding")));
        when(dependencies.findAllByOrderByIdAsc()).thenReturn(List.of(edge(2, 1)));
        when(dependencies.existsByProjectIdAndDependsOnProjectId(1L, 2L)).thenReturn(false);

        ProjectDependencyController controller = new ProjectDependencyController(projects, dependencies);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.addDependency(1L, java.util.Map.of("dependsOnProjectId", 2L)));
        assertEquals(409, error.getStatusCode().value());
        verify(dependencies, never()).save(any());
    }

    @Test void reportsCycleWhenStoredGraphIsCyclic() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.findAll()).thenReturn(List.of(project(1, "Cutting"), project(2, "Welding")));
        when(dependencies.findAllByOrderByIdAsc()).thenReturn(List.of(edge(1, 2), edge(2, 1)));
        ProjectDependencyController controller = new ProjectDependencyController(projects, dependencies);
        ResponseStatusException error = assertThrows(ResponseStatusException.class, controller::dependencyOrder);
        assertEquals(409, error.getStatusCode().value());
    }

    @Test void rejectsDuplicateDependency() {
        ProjectRepository projects = mock(ProjectRepository.class);
        ProjectDependencyRepository dependencies = mock(ProjectDependencyRepository.class);
        when(projects.findById(1L)).thenReturn(Optional.of(project(1, "Cutting")));
        when(projects.findById(2L)).thenReturn(Optional.of(project(2, "Welding")));
        when(dependencies.existsByProjectIdAndDependsOnProjectId(2L, 1L)).thenReturn(true);
        ProjectDependencyController controller = new ProjectDependencyController(projects, dependencies);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> controller.addDependency(2L, java.util.Map.of("dependsOnProjectId", 1L)));
        assertEquals(409, error.getStatusCode().value());
        verify(dependencies, never()).save(any());
    }

    private ProjectDependency edge(long projectId, long prerequisiteId) {
        ProjectDependency edge = new ProjectDependency();
        edge.projectId = projectId;
        edge.dependsOnProjectId = prerequisiteId;
        return edge;
    }
}