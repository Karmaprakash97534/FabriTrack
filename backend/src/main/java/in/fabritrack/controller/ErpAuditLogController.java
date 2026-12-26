package in.fabritrack.controller;

import in.fabritrack.model.ErpAuditLog;
import in.fabritrack.repo.ErpAuditLogRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/erp/audit-logs")
public class ErpAuditLogController {
    private final ErpAuditLogRepository auditLogs;

    public ErpAuditLogController(ErpAuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    @GetMapping
    public List<ErpAuditLog> latestAuditEvents() {
        return auditLogs.findTop200ByOrderByCreatedAtDesc();
    }
}
