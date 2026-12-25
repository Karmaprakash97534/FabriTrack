package in.fabritrack.controller;

import in.fabritrack.service.ErpAiHealthService;
import java.util.Map;
import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.server.ResponseStatusException;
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
    public ResponseEntity<?> cuttingPlan(@Valid @org.springframework.web.bind.annotation.RequestBody CuttingPlanRequest request) {
        if (request.stockLength.compareTo(BigDecimal.ZERO) <= 0 || request.kerf.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock length must be positive and kerf cannot be negative");
        }
        int totalPieces = request.cuts.stream().mapToInt(cut -> cut.quantity).sum();
        if (totalPieces > 2000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A maximum of 2000 individual cuts is supported");
        if (request.cuts.stream().anyMatch(cut -> cut.length.compareTo(request.stockLength) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A requested cut cannot exceed stock length");
        }
        Map<String, Object> payload = Map.of("unit", request.unit, "stock_length", request.stockLength, "kerf", request.kerf,
            "cuts", request.cuts.stream().map(cut -> Map.of("length", cut.length, "quantity", cut.quantity)).toList());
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


    public static class CuttingPlanRequest {
        @Pattern(regexp = "MM|CM|M|IN|FT")
        public String unit = "MM";
        @NotNull @DecimalMin(value = "0.001") @Digits(integer = 9, fraction = 3)
        public BigDecimal stockLength;
        @NotNull @DecimalMin(value = "0.0") @Digits(integer = 5, fraction = 3)
        public BigDecimal kerf;
        @NotEmpty @Size(max = 500) @Valid
        public List<CutDemand> cuts;
    }

    public static class CutDemand {
        @NotNull @DecimalMin(value = "0.001") @Digits(integer = 9, fraction = 3)
        public BigDecimal length;
        @Min(1) @Max(1000)
        public int quantity;
    }


    @org.springframework.web.bind.annotation.PostMapping("/quality-risk")
    public ResponseEntity<?> qualityRisk(@Valid @org.springframework.web.bind.annotation.RequestBody QualityRiskRequest request) {
        try {
            return ResponseEntity.ok(aiHealth.analyzeQualityRisk(request.orderId));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", "unavailable", "message", "AI service is not configured"));
        } catch (RestClientException ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", "unavailable", "message", "AI quality analysis could not be reached"));
        }
    }

    public static class QualityRiskRequest {
        @NotNull @Min(1)
        public Long orderId;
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
