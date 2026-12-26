package in.fabritrack.repo;
import in.fabritrack.model.ErpMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface ErpMaterialRepository extends JpaRepository<ErpMaterial,Long> { Optional<ErpMaterial> findBySkuIgnoreCase(String sku); @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select m from ErpMaterial m where m.id = :id") Optional<ErpMaterial> findByIdForUpdate(@Param("id") Long id); }