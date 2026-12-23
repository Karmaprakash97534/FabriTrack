package in.fabritrack.repo;

import in.fabritrack.model.ProjectUpdate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjectUpdateRepository extends JpaRepository<ProjectUpdate, Long> {
    List<ProjectUpdate> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}