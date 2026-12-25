package in.fabritrack.repo;

import in.fabritrack.model.ErpRemnantMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpRemnantMovementRepository extends JpaRepository<ErpRemnantMovement,Long> {
    List<ErpRemnantMovement> findByRemnantIdOrderByCreatedAtDesc(Long remnantId);
}
