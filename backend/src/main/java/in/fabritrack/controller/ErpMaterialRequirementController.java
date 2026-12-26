package in.fabritrack.controller;

import in.fabritrack.model.ErpBomLine;
import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpStockMovement;
import in.fabritrack.repo.ErpBomLineRepository;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpStockMovementRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@RequestMapping("/api/erp/material-requirements")
public class ErpMaterialRequirementController {
    private final ErpBomLineRepository bomLines;
    private final ErpMaterialRepository materials;
    private final ErpStockMovementRepository movements;

    public ErpMaterialRequirementController(ErpBomLineRepository bomLines,
            ErpMaterialRepository materials, ErpStockMovementRepository movements) {
        this.bomLines = bomLines; this.materials = materials; this.movements = movements;
    }

    @PostMapping("/calculate")
    public Map<String,Object> calculate(@RequestBody RequirementRequest request) {
        if (request.productCode == null || request.productCode.isBlank())
            throw bad("Product code is required");
        if (request.quantity == null || request.quantity.signum() <= 0
                || request.quantity.scale() > 3 || request.quantity.precision() > 12)
            throw bad("Production quantity must be positive with at most 3 decimal places");

        List<ErpBomLine> bom = bomLines.findByProductCodeIgnoreCaseOrderByIdAsc(request.productCode.trim());
        if (bom.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                "No bill of materials found for product code " + request.productCode.trim());

        List<Map<String,Object>> requirements = new ArrayList<>();
        BigDecimal totalEstimatedMaterialCost = BigDecimal.ZERO;
        boolean allAvailable = true;
        for (ErpBomLine component : bom) {
            ErpMaterial material = materials.findById(component.materialId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "BOM refers to missing material id " + component.materialId));
            if (!material.active) throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "BOM contains inactive material " + material.sku);
            BigDecimal required = component.quantityPerUnit.multiply(request.quantity)
                    .setScale(3, RoundingMode.HALF_UP);
            BigDecimal available = movements.findByMaterialIdOrderByCreatedAtDesc(material.id).stream()
                    .map(m -> m.quantityDelta).reduce(material.openingStock, BigDecimal::add)
                    .setScale(3, RoundingMode.HALF_UP);
            BigDecimal shortage = required.subtract(available).max(BigDecimal.ZERO)
                    .setScale(3, RoundingMode.HALF_UP);
            boolean sufficient = shortage.signum() == 0;
            allAvailable &= sufficient;
            BigDecimal lineCost = required.multiply(material.unitCost).setScale(2, RoundingMode.HALF_UP);
            totalEstimatedMaterialCost = totalEstimatedMaterialCost.add(lineCost);
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("materialId", material.id); row.put("sku", material.sku);
            row.put("materialName", material.name); row.put("unit", component.unit);
            row.put("requiredQuantity", required); row.put("availableStock", available);
            row.put("shortageQuantity", shortage); row.put("sufficientStock", sufficient);
            row.put("estimatedCost", lineCost);
            requirements.add(row);
        }
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("productCode", bom.get(0).productCode);
        result.put("productName", bom.get(0).productName);
        result.put("businessUnit", bom.get(0).businessUnit);
        result.put("productionQuantity", request.quantity);
        result.put("allMaterialsAvailable", allAvailable);
        result.put("estimatedMaterialCost", totalEstimatedMaterialCost.setScale(2, RoundingMode.HALF_UP));
        result.put("requirements", requirements);
        return result;
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public static class RequirementRequest {
        public String productCode;
        public BigDecimal quantity;
    }
}