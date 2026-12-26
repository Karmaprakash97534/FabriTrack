package in.fabritrack.repo;

import in.fabritrack.model.ErpBomLine;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ErpBomLineRepository extends JpaRepository<ErpBomLine, Long> {
    List<ErpBomLine> findByProductCodeIgnoreCaseOrderByIdAsc(String productCode);
    boolean existsByProductCodeIgnoreCaseAndMaterialId(String productCode, Long materialId);
}