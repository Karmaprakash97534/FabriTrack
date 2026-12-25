package in.fabritrack.service;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpStockMovement;
import in.fabritrack.model.ErpQualityInspection;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpQualityInspectionRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpStockMovementRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ErpAiHealthService {
    private final String baseUrl;
    private final String serviceToken;
    private final RestClient restClient;
    private final ErpMaterialRepository materials;
    private final ErpStockMovementRepository movements;
    private final ErpQualityInspectionRepository inspections;
    private final ErpProductionOrderRepository productionOrders;

    public ErpAiHealthService(
            @Value("${fabritrack.ai.base-url:}") String baseUrl,
            @Value("${fabritrack.ai.service-token:}") String serviceToken,
            RestClient.Builder builder,
            ErpMaterialRepository materials,
            ErpStockMovementRepository movements,
            ErpQualityInspectionRepository inspections,
            ErpProductionOrderRepository productionOrders) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.serviceToken = serviceToken == null ? "" : serviceToken;
        this.restClient = builder.build();
        this.materials = materials;
        this.movements = movements;
        this.inspections = inspections;
        this.productionOrders = productionOrders;
    }

    public Map<?, ?> checkHealth() {
        ensureConfigured();
        return restClient.get()
            .uri(baseUrl + "/internal/health")
            .header("X-Service-Token", serviceToken)
            .retrieve()
            .body(Map.class);
    }

    public Map<?, ?> analyzeStockRisk() {
        ensureConfigured();
        List<Map<String, Object>> rows = materials.findAll().stream()
            .filter(material -> material.active)
            .map(this::stockRiskInput)
            .toList();

        if (rows.isEmpty()) {
            return Map.of("item_count", 0, "low_stock_count", 0,
                "results", List.of(),
                "note", "No active materials are available for stock analysis.");
        }

        Map<String, Object> payload = Map.of("items", rows);
        return restClient.post()
            .uri(baseUrl + "/internal/stock-risk")
            .header("X-Service-Token", serviceToken)
            .body(payload)
            .retrieve()
            .body(Map.class);
    }

    public Map<?, ?> optimizeCuttingPlan(Map<String, Object> payload) {
        ensureConfigured();
        return restClient.post()
            .uri(baseUrl + "/internal/cutting-plan")
            .header("X-Service-Token", serviceToken)
            .body(payload)
            .retrieve()
            .body(Map.class);
    }


    public Map<?, ?> analyzeQualityRisk(Long orderId) {
        ensureConfigured();
        ErpProductionOrder order = productionOrders.findById(orderId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production order not found"));
        List<ErpQualityInspection> rows = inspections
            .findByProductionOrderIdOrderByInspectionDateDesc(orderId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Record at least one quality inspection before running AI analysis");
        }
        List<Map<String, Object>> samples = rows.stream()
            .sorted(java.util.Comparator.comparing(x -> x.inspectionDate))
            .map(x -> {
                Map<String, Object> sample = new LinkedHashMap<>();
                sample.put("batch_reference", x.inspectionNumber);
                sample.put("inspected_quantity", x.inspectedQuantity);
                sample.put("rejected_quantity", x.rejectedQuantity);
                return sample;
            }).toList();
        Map<String, Object> payload = Map.of("product_code", order.orderNumber, "samples", samples);
        return restClient.post()
            .uri(baseUrl + "/internal/quality-risk")
            .header("X-Service-Token", serviceToken)
            .body(payload)
            .retrieve()
            .body(Map.class);
    }

    private Map<String, Object> stockRiskInput(ErpMaterial material) {
        BigDecimal stock = movements.findByMaterialIdOrderByCreatedAtDesc(material.id)
            .stream()
            .map(ErpStockMovement::quantityDelta)
            .reduce(material.openingStock, BigDecimal::add)
            .setScale(3, RoundingMode.HALF_UP);

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sku", material.sku);
        row.put("name", material.name);
        row.put("unit", material.unit);
        row.put("current_stock", stock.max(BigDecimal.ZERO));
        row.put("reorder_level", material.reorderLevel);
        return row;
    }

    private void ensureConfigured() {
        if (baseUrl.isBlank() || serviceToken.isBlank()) {
            throw new IllegalStateException("AI service is not configured");
        }
    }
}
