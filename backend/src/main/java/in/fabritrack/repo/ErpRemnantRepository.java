package in.fabritrack.repo;

import in.fabritrack.model.ErpRemnant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

public interface ErpRemnantRepository extends JpaRepository<ErpRemnant,Long> {
    List<ErpRemnant> findAllByOrderByCreatedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ErpRemnant r where r.id = :id")
    Optional<ErpRemnant> findByIdForUpdate(@Param("id") Long id);
}
