package in.fabritrack.repo;

import in.fabritrack.model.ErpRemnant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpRemnantRepository extends JpaRepository<ErpRemnant,Long> {
    List<ErpRemnant> findAllByOrderByCreatedAtDesc();
}
