package in.fabritrack.audit;

import in.fabritrack.model.ErpAuditLog;
import in.fabritrack.repo.ErpAuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

public class ErpAuditInterceptor implements HandlerInterceptor {
    private static final Logger log = LoggerFactory.getLogger(ErpAuditInterceptor.class);
    private final ErpAuditLogRepository auditLogs;

    public ErpAuditInterceptor(ErpAuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception exception) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/erp/") || path.startsWith("/api/erp/audit-logs")) return;

        String method = request.getMethod();
        if (!("POST".equals(method) || "PUT".equals(method)
                || "PATCH".equals(method) || "DELETE".equals(method))) return;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String actor = authentication == null || !authentication.isAuthenticated()
                ? "anonymous" : authentication.getName();

        ErpAuditLog entry = new ErpAuditLog();
        entry.actorUsername = actor.length() > 80 ? actor.substring(0, 80) : actor;
        entry.httpMethod = method;
        entry.requestPath = path.length() > 240 ? path.substring(0, 240) : path;
        entry.responseStatus = response.getStatus();
        try {
            auditLogs.save(entry);
        } catch (RuntimeException auditFailure) {
            log.error("Unable to persist FabriTrack ERP audit event for {} {}", method, path, auditFailure);
        }
    }
}
