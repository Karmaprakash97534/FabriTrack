package in.fabritrack.repo;
import in.fabritrack.model.InventoryWarehouse;
import org.springframework.data.jpa.repository.JpaRepository;
public interface InventoryWarehouseRepository extends JpaRepository<InventoryWarehouse,Long> {
 boolean existsByCodeIgnoreCase(String code);
}