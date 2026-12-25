package in.fabritrack.service;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpBomLine;
import in.fabritrack.model.ErpStockMovement;
import in.fabritrack.model.ErpQualityInspection;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpQualityInspectionRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpBomLineRepository;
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
    private final ErpBomLineRepository bomLines;
    private final ErpStockMovementRepository movements;
    private final ErpQualityInspectionRepository inspections;
    private final ErpProductionOrderRepository productionOrders;

    public ErpAiHealthService(
            @Value("${fabritrack.ai.base-url:}") String baseUrl,
            @Value("${fabritrack.ai.service-token:}") String serviceToken,
            RestClient.Builder builder,
            ErpMaterialRepository materials,
            ErpBomLineRepository bomLines,
            ErpStockMovementRepository movements,
            ErpQualityInspectionRepository inspections,
            ErpProductionOrderRepository productionOrders) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.serviceToken = serviceToken == null ? "" : serviceToken;
        this.restClient = builder.build();
        this.materials = materials;
        this.bomLines = bomLines;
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


    public Map<?, ?> createProductionPlan(Map<String, Object> request) {
        ensureConfigured();
        Object rawOrders = request.get("orders");
        if (!(rawOrders instanceof List<?> requested) || requested.isEmpty() || requested.size() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select between 1 and 200 production orders");
        }
        java.util.Set<Long> ids = new java.util.HashSet<>();
        List<Map<String, Object>> planOrders = new java.util.ArrayList<>();
        for (Object item : requested) {
            if (!(item instanceof Map<?, ?> row) || !(row.get("order_id") instanceof Number idValue)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each selected order needs a valid order ID");
            }
            Long id = idValue.longValue();
            if (!ids.add(id)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate production order selected");
            ErpProductionOrder order = productionOrders.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production order " + id + " not found"));
            if (java.util.Set.of("COMPLETED", "CANCELLED").contains(order.status)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Completed or cancelled orders cannot be planned");
            }
            if (order.targetDate == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Set a target date for order " + order.orderNumber + " before planning");
            }
            Object hours = row.get("estimated_hours");
            Object priority = row.get("priority");
            BigDecimal estimatedHours;
            int priorityValue;
            try {
                estimatedHours = new BigDecimal(String.valueOf(hours));
                priorityValue = Integer.parseInt(String.valueOf(priority));
            } catch (RuntimeException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter valid estimated hours and priority for every order");
            }
            if (estimatedHours.signum() <= 0 || estimatedHours.compareTo(new BigDecimal("10000")) > 0
                    || estimatedHours.scale() > 2 || priorityValue < 1 || priorityValue > 5) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estimated hours must be positive (max 2 decimals) and priority must be 1–5");
            }
            Map<String, Object> planOrder = new LinkedHashMap<>();
            planOrder.put("order_id", order.id);
            planOrder.put("order_number", order.orderNumber);
            planOrder.put("product_name", order.productName);
            planOrder.put("product_code", order.productCode);
            planOrder.put("production_quantity", order.quantity);
            planOrder.put("due_date", order.targetDate);
            planOrder.put("estimated_hours", estimatedHours);
            planOrder.put("priority", priorityValue);
            planOrders.add(planOrder);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("planning_date", request.get("planningDate"));
        payload.put("daily_capacity_hours", request.get("dailyCapacityHours"));
        payload.put("orders", planOrders);
        Map<?, ?> aiResult = restClient.post()
            .uri(baseUrl + "/internal/production-plan")
            .header("X-Service-Token", serviceToken)
            .body(payload)
            .retrieve()
            .body(Map.class);
        Map<String, Object> result = new LinkedHashMap<>();
        if (aiResult != null) {
            for (Map.Entry<?, ?> entry : aiResult.entrySet()) {
                if (entry.getKey() instanceof String key) {
                    result.put(key, entry.getValue());
                }
            }
        }
        result.put("material_readiness", buildMaterialReadiness(planOrders));
        return result;
    }


    private List<Map<String, Object>> buildMaterialReadiness(List<Map<String, Object>> orders) {
        List<Map<String, Object>> readiness = new java.util.ArrayList<>();
        for (Map<String, Object> orderRow : orders) {
            String code = String.valueOf(orderRow.getOrDefault("product_code", "")).trim();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("order_number", orderRow.get("order_number"));
            row.put("product_name", orderRow.get("product_name"));
            row.put("product_code", code.isBlank() ? null : code);
            if (code.isBlank()) {
                row.put("status", "PRODUCT_CODE_MISSING");
                row.put("materials", List.of());
                readiness.add(row);
                continue;
            }

            List<ErpBomLine> lines = bomLines.findByProductCodeIgnoreCaseOrderByIdAsc(code);
            if (lines.isEmpty()) {
                row.put("status", "BOM_MISSING");
                row.put("materials", List.of());
                readiness.add(row);
                continue;
            }

            BigDecimal productionQty = (BigDecimal) orderRow.get("production_quantity");
            Map<Long, List<ErpBomLine>> groupedLines = lines.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                    line -> line.materialId, LinkedHashMap::new, java.util.stream.Collectors.toList()));
            List<Map<String, Object>> requirements = new java.util.ArrayList<>();
            boolean shortage = false;
            boolean dataReview = false;

            for (Map.Entry<Long, List<ErpBomLine>> entry : groupedLines.entrySet()) {
                List<ErpBomLine> materialLines = entry.getValue();
                ErpMaterial material = materials.findById(entry.getKey()).orElse(null);
                if (material == null || !material.active) {
                    dataReview = true;
                    Map<String, Object> unavailable = new LinkedHashMap<>();
                    unavailable.put("material_id", entry.getKey());
                    unavailable.put("status", "MATERIAL_UNAVAILABLE");
                    requirements.add(unavailable);
                    continue;
                }

                boolean unitsMatch = materialLines.stream().allMatch(line ->
                    line.unit != null && material.unit != null
                    && line.unit.trim().equalsIgnoreCase(material.unit.trim()));
                if (!unitsMatch) {
                    dataReview = true;
                    Map<String, Object> mismatch = new LinkedHashMap<>();
                    mismatch.put("material_sku", material.sku);
                    mismatch.put("material_name", material.name);
                    mismatch.put("bom_units", materialLines.stream().map(line -> line.unit).distinct().toList());
                    mismatch.put("material_unit", material.unit);
                    mismatch.put("status", "UNIT_MISMATCH");
                    requirements.add(mismatch);
                    continue;
                }

                BigDecimal quantityPerUnit = materialLines.stream()
                    .map(line -> line.quantityPerUnit)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal required = quantityPerUnit.multiply(productionQty)
                    .setScale(3, RoundingMode.HALF_UP);
                BigDecimal available = movements.findByMaterialIdOrderByCreatedAtDesc(material.id).stream()
                    .map(ErpStockMovement::quantityDelta)
                    .reduce(material.openingStock, BigDecimal::add)
                    .max(BigDecimal.ZERO)
                    .setScale(3, RoundingMode.HALF_UP);
                BigDecimal deficit = required.subtract(available).max(BigDecimal.ZERO)
                    .setScale(3, RoundingMode.HALF_UP);
                if (deficit.signum() > 0) shortage = true;

                Map<String, Object> materialRow = new LinkedHashMap<>();
                materialRow.put("material_sku", material.sku);
                materialRow.put("material_name", material.name);
                materialRow.put("unit", material.unit);
                materialRow.put("required", required);
                materialRow.put("available", available);
                materialRow.put("shortage", deficit);
                materialRow.put("status", deficit.signum() > 0 ? "SHORTAGE" : "READY");
                requirements.add(materialRow);
            }
            row.put("status", dataReview ? "DATA_REVIEW" : shortage ? "SHORTAGE" : "READY");
            row.put("materials", requirements);
            readiness.add(row);
        }
        return readiness;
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
