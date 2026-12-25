package in.fabritrack.repo;
import in.fabritrack.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface ProjectRepository extends JpaRepository<Project,Long> {
 List<Project> findByCustomerIdOrderByIdDesc(Long customerId);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select p from Project p where p.id = :projectId")
 Optional<Project> findByIdForUpdate(@Param("projectId") Long projectId);
}
