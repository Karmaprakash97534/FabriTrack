package in.fabritrack.repo;

import in.fabritrack.model.ErpAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ErpAuditLogRepository extends JpaRepository<ErpAuditLog, Long> {
    List<ErpAuditLog> findTop200ByOrderByCreatedAtDesc();
}
