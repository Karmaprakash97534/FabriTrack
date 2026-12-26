package in.fabritrack.repo;

import in.fabritrack.model.GoodsReceivedNoteLine;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoodsReceivedNoteLineRepository extends JpaRepository<GoodsReceivedNoteLine, Long> {
    List<GoodsReceivedNoteLine> findByGoodsReceivedNoteIdOrderByIdAsc(Long goodsReceivedNoteId);
}
