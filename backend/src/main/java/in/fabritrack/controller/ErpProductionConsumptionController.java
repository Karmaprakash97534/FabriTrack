package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@RequestMapping("/api/erp/production-orders")
public class ErpProductionConsumptionController {
    private final ErpProductionOrderRepository orders;
    private final ErpBomLineRepository bomLines;
    private final ErpMaterialRepository materials;
    private final ErpStockMovementRepository movements;

    public ErpProductionConsumptionController(ErpProductionOrderRepository orders,
            ErpBomLineRepository bomLines, ErpMaterialRepository materials,
            ErpStockMovementRepository movements) {
        this.orders=orders; this.bomLines=bomLines; this.materials=materials; this.movements=movements;
    }

    @PostMapping("/{orderId}/material-issues")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String,Object> issue(@PathVariable Long orderId, @RequestBody IssueRequest request) {
        if (request.productCode==null || request.productCode.isBlank() || request.materialId==null
                || request.quantity==null || request.quantity.signum()<=0
                || request.quantity.scale()>3 || request.quantity.precision()>14
                || (request.requestId!=null && request.requestId.length()>100))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Product code, material, positive quantity and a request ID of at most 100 characters are required");
        if (request.requestId!=null) request.requestId=request.requestId.trim();
        if (request.requestId!=null && request.requestId.isEmpty()) request.requestId=null;
        ErpProductionOrder order=orders.findByIdForUpdate(orderId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Production order not found"));
        if (!Set.of("PLANNED","IN_PROGRESS").contains(order.status))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Materials can only be issued to planned or in-progress orders");
        List<ErpBomLine> bom=bomLines.findByProductCodeIgnoreCaseOrderByIdAsc(request.productCode.trim());
        if (bom.isEmpty() || !bom.get(0).productName.equalsIgnoreCase(order.productName))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Product code does not match this production order BOM");
        List<ErpBomLine> components=bom.stream().filter(line->line.materialId.equals(request.materialId)).toList();
        if (components.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Material is not part of this product BOM");
        ErpMaterial material=materials.findByIdForUpdate(request.materialId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Material not found"));
        if (!material.active) throw new ResponseStatusException(HttpStatus.CONFLICT,"Inactive material cannot be issued");
        boolean unitsMatch=components.stream().allMatch(line->line.unit!=null && material.unit!=null
                && line.unit.trim().equalsIgnoreCase(material.unit.trim()));
        if (!unitsMatch)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"BOM unit does not match the material master unit");

        String reference="PROD:"+order.orderNumber+":"+material.id;
        String idempotencyKey=request.requestId==null || request.requestId.isBlank() ? null
                : java.util.UUID.nameUUIDFromBytes((reference+":"+request.requestId).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        if (idempotencyKey!=null) {
            Optional<ErpStockMovement> previousRequest=movements.findByIdempotencyKey(idempotencyKey);
            if (previousRequest.isPresent()) {
                ErpStockMovement previous=previousRequest.get();
                if (!reference.equals(previous.reference) || !material.id.equals(previous.materialId)
                        || !"PRODUCTION_ISSUE".equals(previous.movementType)
                        || previous.quantityDelta.compareTo(request.quantity.negate())!=0)
                    throw new ResponseStatusException(HttpStatus.CONFLICT,"Idempotency key was already used for a different request");
                Map<String,Object> replay=new LinkedHashMap<>();
                replay.put("productionOrderId",order.id); replay.put("orderNumber",order.orderNumber);
                replay.put("materialId",material.id); replay.put("sku",material.sku);
                replay.put("issuedQuantity",request.quantity); replay.put("movementId",previous.id);
                replay.put("idempotentReplay",true);
                return replay;
            }
        }
        BigDecimal alreadyIssued=movements.findByMaterialIdOrderByCreatedAtDesc(material.id).stream()
                .filter(m->"PRODUCTION_ISSUE".equals(m.movementType) && reference.equals(m.reference))
                .map(m->m.quantityDelta.abs()).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal quantityPerUnit=components.stream().map(line->line.quantityPerUnit)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal maximum=quantityPerUnit.multiply(order.quantity).setScale(3,RoundingMode.HALF_UP);
        if (alreadyIssued.add(request.quantity).compareTo(maximum)>0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Issue quantity exceeds BOM requirement for this production order");
        BigDecimal stock=movements.findByMaterialIdOrderByCreatedAtDesc(material.id).stream()
                .map(m->m.quantityDelta).reduce(material.openingStock,BigDecimal::add);
        if (stock.compareTo(request.quantity)<0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient stock for production issue");

        ErpStockMovement movement=new ErpStockMovement();
        movement.materialId=material.id; movement.quantityDelta=request.quantity.negate();
        movement.movementType="PRODUCTION_ISSUE";
        movement.reason="Material issued to production order "+order.orderNumber;
        movement.reference=reference; movement.idempotencyKey=idempotencyKey;
        movements.save(movement);

        Map<String,Object> result=new LinkedHashMap<>();
        result.put("productionOrderId",order.id); result.put("orderNumber",order.orderNumber);
        result.put("materialId",material.id); result.put("sku",material.sku);
        result.put("issuedQuantity",request.quantity);
        result.put("totalIssuedQuantity",alreadyIssued.add(request.quantity));
        result.put("remainingBomQuantity",maximum.subtract(alreadyIssued.add(request.quantity)));
        result.put("stockAfterIssue",stock.subtract(request.quantity).setScale(3,RoundingMode.HALF_UP));
        return result;
    }

    public static class IssueRequest {
        public String requestId;
        public String productCode;
        public Long materialId;
        public BigDecimal quantity;
    }
}