package in.fabritrack.repo;
import in.fabritrack.model.InventoryMaterial;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface InventoryMaterialRepository extends JpaRepository<InventoryMaterial,Long> {
 boolean existsBySkuIgnoreCase(String sku);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select m from InventoryMaterial m where m.id=:id")
 Optional<InventoryMaterial> findByIdForUpdate(@Param("id") Long id);
}