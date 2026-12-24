package in.fabritrack.service;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ErpAiHealthService {
    private final String baseUrl;
    private final String serviceToken;
    private final RestClient restClient;

    public ErpAiHealthService(
            @Value("${fabritrack.ai.base-url:}") String baseUrl,
            @Value("${fabritrack.ai.service-token:}") String serviceToken,
            RestClient.Builder builder) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.serviceToken = serviceToken == null ? "" : serviceToken;
        this.restClient = builder.build();
    }

    public Map<?, ?> checkHealth() {
        if (baseUrl.isBlank() || serviceToken.isBlank()) {
            throw new IllegalStateException("AI service is not configured");
        }
        return restClient.get()
            .uri(baseUrl + "/internal/health")
            .header("X-Service-Token", serviceToken)
            .retrieve()
            .body(Map.class);
    }
}
