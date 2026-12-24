package in.fabritrack.controller;

import in.fabritrack.service.ErpAiHealthService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

@RestController
@RequestMapping("/api/erp/ai")
public class ErpAiHealthController {
    private final ErpAiHealthService aiHealth;

    public ErpAiHealthController(ErpAiHealthService aiHealth) {
        this.aiHealth = aiHealth;
    }

    @GetMapping("/health")
    public ResponseEntity<?> health() {
        try {
            return ResponseEntity.ok(aiHealth.checkHealth());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "unavailable", "message", "AI service is not configured"));
        } catch (RestClientException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", "unavailable", "message", "AI service could not be reached"));
        }
    }

    @org.springframework.web.bind.annotation.PostMapping("/cutting-plan")
    public ResponseEntity<?> cuttingPlan(@org.springframework.web.bind.annotation.RequestBody Map<String, Object> payload) {
        try {
            return ResponseEntity.ok(aiHealth.optimizeCuttingPlan(payload));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "unavailable", "message", "AI service is not configured"));
        } catch (RestClientException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", "unavailable", "message", "AI cutting planner could not be reached or rejected the request"));
        }
    }

    @GetMapping("/stock-risk")
    public ResponseEntity<?> stockRisk() {
        try {
            return ResponseEntity.ok(aiHealth.analyzeStockRisk());
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "unavailable", "message", "AI service is not configured"));
        } catch (RestClientException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", "unavailable", "message", "AI service could not be reached"));
        }
    }
}
