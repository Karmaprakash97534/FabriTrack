package in.fabritrack.audit;

import in.fabritrack.repo.ErpAuditLogRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ErpAuditWebConfig implements WebMvcConfigurer {
    private final ErpAuditLogRepository auditLogs;

    public ErpAuditWebConfig(ErpAuditLogRepository auditLogs) {
        this.auditLogs = auditLogs;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ErpAuditInterceptor(auditLogs));
    }
}
