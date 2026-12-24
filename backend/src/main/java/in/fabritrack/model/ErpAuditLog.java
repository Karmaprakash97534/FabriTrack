package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "erp_audit_logs", indexes = {
    @Index(name = "idx_erp_audit_created_at", columnList = "created_at"),
    @Index(name = "idx_erp_audit_actor", columnList = "actor_username")
})
public class ErpAuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "actor_username", nullable = false, length = 80)
    public String actorUsername;

    @Column(name = "http_method", nullable = false, length = 10)
    public String httpMethod;

    @Column(name = "request_path", nullable = false, length = 240)
    public String requestPath;

    @Column(name = "response_status", nullable = false)
    public int responseStatus;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
