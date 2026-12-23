package in.fabritrack.repo;
import in.fabritrack.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ProjectRepository extends JpaRepository<Project,Long> {
 List<Project> findByCustomerIdOrderByIdDesc(Long customerId);
}
