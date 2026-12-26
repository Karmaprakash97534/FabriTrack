package in.fabritrack.repo;

import in.fabritrack.model.ErpUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ErpUserRepository extends JpaRepository<ErpUser, Long> {
    Optional<ErpUser> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
    long countByRoleAndEnabledTrue(String role);
    List<ErpUser> findAllByOrderByUsernameAsc();
}
