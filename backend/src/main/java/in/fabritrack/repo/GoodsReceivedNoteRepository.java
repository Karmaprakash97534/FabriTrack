package in.fabritrack.repo;

import in.fabritrack.model.GoodsReceivedNote;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface GoodsReceivedNoteRepository extends JpaRepository<GoodsReceivedNote, Long> {
    boolean existsByGrnNumberIgnoreCase(String grnNumber);
    List<GoodsReceivedNote> findAllByOrderByCreatedAtDesc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GoodsReceivedNote g where g.id=:id")
    Optional<GoodsReceivedNote> findByIdForUpdate(@Param("id") Long id);
}
