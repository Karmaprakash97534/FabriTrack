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
public class ErpCuttingController {
    private final ErpProductionOrderRepository orders;
    private final ErpBomLineRepository bomLines;
    private final ErpMaterialRepository materials;
    private final ErpStockMovementRepository movements;
    private final ErpCuttingRecordRepository cuttingRecords;

    public ErpCuttingController(ErpProductionOrderRepository orders, ErpBomLineRepository bomLines,
            ErpMaterialRepository materials, ErpStockMovementRepository movements,
            ErpCuttingRecordRepository cuttingRecords) {
        this.orders=orders; this.bomLines=bomLines; this.materials=materials;
        this.movements=movements; this.cuttingRecords=cuttingRecords;
    }

    @PostMapping("/{orderId}/cutting-records")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ErpCuttingRecord create(@PathVariable Long orderId, @RequestBody CuttingRequest request) {
        ErpProductionOrder order=orders.findById(orderId)
                .orElseThrow(()->missing("Production order not found"));
        if (!Set.of("PLANNED","IN_PROGRESS").contains(order.status))
            throw conflict("Cutting is allowed only for planned or in-progress orders");
        if (request.productCode==null || request.productCode.isBlank() || request.materialId==null
                || request.inputQuantity==null || request.usableQuantity==null
                || request.inputQuantity.signum()<=0 || request.usableQuantity.signum()<0
                || request.inputQuantity.scale()>3 || request.usableQuantity.scale()>3
                || request.inputQuantity.precision()>14 || request.usableQuantity.precision()>14)
            throw bad("Product code, material, positive input and non-negative usable quantity are required");
        if (request.usableQuantity.compareTo(request.inputQuantity)>0)
            throw bad("Usable quantity cannot exceed input quantity");
        List<ErpBomLine> bom=bomLines.findByProductCodeIgnoreCaseOrderByIdAsc(request.productCode.trim());
        if (bom.isEmpty() || !bom.get(0).productName.equalsIgnoreCase(order.productName))
            throw conflict("Product code does not match this production order BOM");
        ErpBomLine component=bom.stream().filter(x->x.materialId.equals(request.materialId)).findFirst()
                .orElseThrow(()->bad("Material is not part of this product BOM"));
        ErpMaterial material=materials.findById(request.materialId)
                .orElseThrow(()->missing("Material not found"));
        if (!material.active) throw conflict("Inactive material cannot be cut");
        BigDecimal previouslyCut=cuttingRecords.findByProductionOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(x->x.materialId.equals(material.id)).map(x->x.inputQuantity)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal bomLimit=component.quantityPerUnit.multiply(order.quantity).setScale(3,RoundingMode.HALF_UP);
        if (previouslyCut.add(request.inputQuantity).compareTo(bomLimit)>0)
            throw conflict("Cutting input exceeds BOM requirement for this production order");
        BigDecimal stock=movements.findByMaterialIdOrderByCreatedAtDesc(material.id).stream()
                .map(x->x.quantityDelta).reduce(material.openingStock,BigDecimal::add);
        if (stock.compareTo(request.inputQuantity)<0)
            throw conflict("Insufficient stock for cutting input");

        BigDecimal wastage=request.inputQuantity.subtract(request.usableQuantity).setScale(3,RoundingMode.HALF_UP);
        ErpCuttingRecord record=new ErpCuttingRecord();
        record.productionOrderId=orderId; record.materialId=material.id;
        record.reference="CUT:"+order.orderNumber+":"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        record.inputQuantity=request.inputQuantity; record.usableQuantity=request.usableQuantity;
        record.wastageQuantity=wastage; record.unit=component.unit;
        record.notes=request.notes==null?"":request.notes.trim();
        if(record.notes.length()>500) throw bad("Notes cannot exceed 500 characters");
        cuttingRecords.save(record);

        ErpStockMovement movement=new ErpStockMovement();
        movement.materialId=material.id; movement.quantityDelta=request.inputQuantity.negate();
        movement.movementType="CUTTING_ISSUE";
        movement.reason="Cutting for production order "+order.orderNumber;
        movement.reference=record.reference;
        movements.save(movement);
        return record;
    }

    @GetMapping("/{orderId}/cutting-records")
    public List<ErpCuttingRecord> list(@PathVariable Long orderId) {
        if(!orders.existsById(orderId)) throw missing("Production order not found");
        return cuttingRecords.findByProductionOrderIdOrderByCreatedAtDesc(orderId);
    }

    public static class CuttingRequest {
        public String productCode;
        public Long materialId;
        public BigDecimal inputQuantity;
        public BigDecimal usableQuantity;
        public String notes;
    }
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}