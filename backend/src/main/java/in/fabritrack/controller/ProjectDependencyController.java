package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectDependency;
import in.fabritrack.repo.ProjectDependencyRepository;
import in.fabritrack.repo.ProjectRepository;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/projects")
public class ProjectDependencyController {
    private final ProjectRepository projects;
    private final ProjectDependencyRepository dependencies;

    public ProjectDependencyController(ProjectRepository projects, ProjectDependencyRepository dependencies) {
        this.projects = projects;
        this.dependencies = dependencies;
    }

    @GetMapping("/{projectId}/dependencies")
    public Map<String, Object> dependenciesForProject(@PathVariable Long projectId) {
        requireProject(projectId);
        List<Map<String, Object>> rows = dependencies.findByProjectIdOrderByIdAsc(projectId).stream()
            .map(edge -> {
                Project prerequisite = projects.findById(edge.dependsOnProjectId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "A dependency references a project that no longer exists."));
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("dependencyId", edge.id);
                row.put("projectId", edge.projectId);
                row.put("dependsOnProjectId", prerequisite.id);
                row.put("dependsOnProjectName", prerequisite.projectName);
                return row;
            }).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", projectId);
        result.put("dependencies", rows);
        return result;
    }

    @PostMapping("/{projectId}/dependencies")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> addDependency(@PathVariable Long projectId,
            @RequestBody Map<String, Long> body) {
        Project project = requireProject(projectId);
        Long prerequisiteId = body == null ? null : body.get("dependsOnProjectId");
        if (prerequisiteId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dependsOnProjectId is required.");
        }
        requireProject(prerequisiteId);
        if (projectId.equals(prerequisiteId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A project cannot depend on itself.");
        }
        if (dependencies.existsByProjectIdAndDependsOnProjectId(projectId, prerequisiteId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This project dependency already exists.");
        }
        if (wouldCreateCycle(projectId, prerequisiteId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dependency rejected because it would create a circular project dependency.");
        }

        ProjectDependency edge = new ProjectDependency();
        edge.projectId = projectId;
        edge.dependsOnProjectId = prerequisiteId;
        dependencies.save(edge);

        Project prerequisite = requireProject(prerequisiteId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", project.id);
        result.put("projectName", project.projectName);
        result.put("dependsOnProjectId", prerequisite.id);
        result.put("dependsOnProjectName", prerequisite.projectName);
        result.put("message", "Dependency saved. This project must wait for its prerequisite.");
        return result;
    }

    @DeleteMapping("/{projectId}/dependencies/{prerequisiteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void removeDependency(@PathVariable Long projectId, @PathVariable Long prerequisiteId) {
        requireProject(projectId);
        requireProject(prerequisiteId);
        if (!dependencies.existsByProjectIdAndDependsOnProjectId(projectId, prerequisiteId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project dependency not found.");
        }
        dependencies.deleteByProjectIdAndDependsOnProjectId(projectId, prerequisiteId);
    }

    @GetMapping("/dependency-order")
    public Map<String, Object> dependencyOrder() {
        List<Project> allProjects = projects.findAll();
        Map<Long, Project> byId = new HashMap<>();
        Map<Long, Integer> indegree = new HashMap<>();
        Map<Long, List<Long>> outgoing = new HashMap<>();
        for (Project project : allProjects) {
            byId.put(project.id, project);
            indegree.put(project.id, 0);
            outgoing.put(project.id, new ArrayList<>());
        }
        for (ProjectDependency edge : dependencies.findAllByOrderByIdAsc()) {
            if (!byId.containsKey(edge.projectId) || !byId.containsKey(edge.dependsOnProjectId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A dependency references a project that no longer exists.");
            }
            outgoing.get(edge.dependsOnProjectId).add(edge.projectId);
            indegree.put(edge.projectId, indegree.get(edge.projectId) + 1);
        }

        PriorityQueue<Long> ready = new PriorityQueue<>();
        indegree.forEach((id, degree) -> { if (degree == 0) ready.offer(id); });
        List<Map<String, Object>> ordered = new ArrayList<>();
        while (!ready.isEmpty()) {
            Long id = ready.poll();
            Project project = byId.get(id);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("projectId", id);
            row.put("projectName", project.projectName);
            row.put("status", project.status);
            row.put("targetDate", project.targetDate);
            ordered.add(row);
            for (Long next : outgoing.get(id)) {
                int remaining = indegree.compute(next, (key, value) -> value - 1);
                if (remaining == 0) ready.offer(next);
            }
        }
        if (ordered.size() != allProjects.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Circular project dependencies detected. Remove a dependency cycle before requesting the execution order.");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("algorithm", "KAHN_TOPOLOGICAL_SORT");
        result.put("projectCount", ordered.size());
        result.put("executionOrder", ordered);
        return result;
    }

    private Project requireProject(Long id) {
        return projects.findById(id).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private boolean wouldCreateCycle(Long projectId, Long prerequisiteId) {
        // Edges point from prerequisite to dependent. Adding prerequisite -> project
        // creates a cycle exactly when project can already reach prerequisite.
        Map<Long, List<Long>> outgoing = new HashMap<>();
        for (ProjectDependency edge : dependencies.findAllByOrderByIdAsc()) {
            outgoing.computeIfAbsent(edge.dependsOnProjectId, ignored -> new ArrayList<>()).add(edge.projectId);
        }
        Set<Long> visited = new HashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(projectId);
        while (!queue.isEmpty()) {
            Long current = queue.removeFirst();
            if (!visited.add(current)) continue;
            if (current.equals(prerequisiteId)) return true;
            queue.addAll(outgoing.getOrDefault(current, List.of()));
        }
        return false;
    }
}