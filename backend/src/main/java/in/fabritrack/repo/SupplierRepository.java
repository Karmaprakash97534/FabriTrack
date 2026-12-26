package in.fabritrack.repo;

import in.fabritrack.model.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    boolean existsByGstinIgnoreCase(String gstin);
}
