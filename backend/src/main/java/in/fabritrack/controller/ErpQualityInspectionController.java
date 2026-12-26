package in.fabritrack.controller;

import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.model.ErpQualityInspection;
import in.fabritrack.repo.ErpProductionOrderRepository;
import in.fabritrack.repo.ErpQualityInspectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/erp/production-orders")
public class ErpQualityInspectionController {
    private final ErpProductionOrderRepository orders;
    private final ErpQualityInspectionRepository inspections;
    public ErpQualityInspectionController(ErpProductionOrderRepository orders,
            ErpQualityInspectionRepository inspections) {
        this.orders=orders; this.inspections=inspections;
    }

    @PostMapping("/{orderId}/quality-inspections")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ErpQualityInspection create(@PathVariable Long orderId, @RequestBody InspectionRequest request) {
        ErpProductionOrder order=orders.findById(orderId)
                .orElseThrow(()->missing("Production order not found"));
        if(request.inspectedQuantity==null || request.acceptedQuantity==null || request.rejectedQuantity==null)
            throw bad("Inspected, accepted and rejected quantities are required");
        for(BigDecimal value:List.of(request.inspectedQuantity,request.acceptedQuantity,request.rejectedQuantity))
            if(value.signum()<0 || value.scale()>3 || value.precision()>14)
                throw bad("Inspection quantities must be non-negative with at most 3 decimal places");
        if(request.inspectedQuantity.signum()<=0)
            throw bad("Inspected quantity must be greater than zero");
        if(request.acceptedQuantity.add(request.rejectedQuantity).compareTo(request.inspectedQuantity)!=0)
            throw bad("Accepted plus rejected quantity must equal inspected quantity");
        if(request.inspectionDate==null || request.inspectionDate.isAfter(LocalDate.now()))
            throw bad("Inspection date is required and cannot be in the future");
        if(request.defectNotes!=null && request.defectNotes.length()>1200)
            throw bad("Defect notes cannot exceed 1200 characters");
        if(request.correctiveAction!=null && request.correctiveAction.length()>1200)
            throw bad("Corrective action cannot exceed 1200 characters");
        BigDecimal inspectedBefore=inspections.findByProductionOrderIdOrderByInspectionDateDesc(orderId).stream()
                .map(x->x.inspectedQuantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(inspectedBefore.add(request.inspectedQuantity).compareTo(order.quantity)>0)
            throw conflict("Total inspected quantity cannot exceed production order quantity");

        ErpQualityInspection record=new ErpQualityInspection();
        record.productionOrderId=orderId;
        record.inspectionNumber="QC-"+order.orderNumber+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        record.inspectionDate=request.inspectionDate;
        record.inspectedQuantity=request.inspectedQuantity;
        record.acceptedQuantity=request.acceptedQuantity;
        record.rejectedQuantity=request.rejectedQuantity;
        record.outcome=request.rejectedQuantity.signum()==0?"PASS":
                request.acceptedQuantity.signum()==0?"FAIL":"REWORK";
        record.defectNotes=request.defectNotes==null?"":request.defectNotes.trim();
        record.correctiveAction=request.correctiveAction==null?"":request.correctiveAction.trim();
        return inspections.save(record);
    }

    @GetMapping("/{orderId}/quality-inspections")
    public List<ErpQualityInspection> list(@PathVariable Long orderId) {
        if(!orders.existsById(orderId)) throw missing("Production order not found");
        return inspections.findByProductionOrderIdOrderByInspectionDateDesc(orderId);
    }

    @GetMapping("/{orderId}/quality-summary")
    public Map<String,Object> summary(@PathVariable Long orderId) {
        ErpProductionOrder order=orders.findById(orderId).orElseThrow(()->missing("Production order not found"));
        List<ErpQualityInspection> rows=inspections.findByProductionOrderIdOrderByInspectionDateDesc(orderId);
        BigDecimal inspected=rows.stream().map(x->x.inspectedQuantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal accepted=rows.stream().map(x->x.acceptedQuantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal rejected=rows.stream().map(x->x.rejectedQuantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("orderNumber",order.orderNumber); result.put("orderQuantity",order.quantity);
        result.put("inspectedQuantity",inspected); result.put("acceptedQuantity",accepted);
        result.put("rejectedQuantity",rejected);
        result.put("pendingInspectionQuantity",order.quantity.subtract(inspected));
        result.put("inspectionCount",rows.size());
        return result;
    }

    public static class InspectionRequest {
        public LocalDate inspectionDate;
        public BigDecimal inspectedQuantity;
        public BigDecimal acceptedQuantity;
        public BigDecimal rejectedQuantity;
        public String defectNotes;
        public String correctiveAction;
    }
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}