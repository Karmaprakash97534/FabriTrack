package in.fabritrack.repo;

import in.fabritrack.model.ProjectDependency;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectDependencyRepository extends JpaRepository<ProjectDependency, Long> {
    List<ProjectDependency> findAllByOrderByIdAsc();
    List<ProjectDependency> findByProjectIdOrderByIdAsc(Long projectId);
    boolean existsByProjectIdAndDependsOnProjectId(Long projectId, Long dependsOnProjectId);
    boolean existsByProjectIdOrDependsOnProjectId(Long projectId, Long dependsOnProjectId);
    void deleteByProjectIdAndDependsOnProjectId(Long projectId, Long dependsOnProjectId);
}