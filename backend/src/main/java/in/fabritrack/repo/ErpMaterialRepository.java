package in.fabritrack.repo;
import in.fabritrack.model.ErpMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ErpMaterialRepository extends JpaRepository<ErpMaterial,Long> { Optional<ErpMaterial> findBySkuIgnoreCase(String sku); }