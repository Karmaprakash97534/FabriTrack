package in.fabritrack.controller;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpRemnant;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpRemnantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/erp/remnants")
public class ErpRemnantController {
    private final ErpRemnantRepository remnants;
    private final ErpMaterialRepository materials;

    public ErpRemnantController(ErpRemnantRepository remnants, ErpMaterialRepository materials) {
        this.remnants=remnants; this.materials=materials;
    }

    @GetMapping
    public List<RemnantView> list() {
        return remnants.findAllByOrderByCreatedAtDesc().stream().map(row -> {
            ErpMaterial material=materials.findById(row.materialId).orElse(null);
            return new RemnantView(row.id,row.reference,row.materialId,
                material==null?"Unknown":material.sku,material==null?"Unknown":material.name,
                row.quantity,row.unit,row.location,row.sourceReference,row.notes,row.status,row.createdAt);
        }).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ErpRemnant create(@RequestBody RemnantRequest request) {
        if(request.materialId==null || request.quantity==null || request.quantity.signum()<=0
                || request.quantity.scale()>3 || request.quantity.precision()>14)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Material and a positive quantity (max 3 decimals) are required");
        if(exceeds(request.location,100) || exceeds(request.sourceReference,80) || exceeds(request.notes,300))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Location, source reference or notes exceed allowed length");
        ErpMaterial material=materials.findById(request.materialId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Material not found"));
        if(!material.active) throw new ResponseStatusException(HttpStatus.CONFLICT,"Inactive material cannot be registered as a remnant");
        if(request.unit==null || !material.unit.equalsIgnoreCase(request.unit.trim()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Remnant unit must match the selected material unit");
        ErpRemnant row=new ErpRemnant();
        row.reference="REM:"+UUID.randomUUID().toString().substring(0,12).toUpperCase(Locale.ROOT);
        row.materialId=material.id; row.quantity=request.quantity; row.unit=material.unit;
        row.location=clean(request.location); row.sourceReference=clean(request.sourceReference);
        row.notes=clean(request.notes); row.status="AVAILABLE";
        return remnants.save(row);
    }

    private boolean exceeds(String value,int max){return value!=null && value.length()>max;}
    private String clean(String value){return value==null?null:value.trim();}
    public static class RemnantRequest {
        public Long materialId;
        public BigDecimal quantity;
        public String unit;
        public String location;
        public String sourceReference;
        public String notes;
    }
    public record RemnantView(Long id,String reference,Long materialId,String materialSku,
        String materialName,BigDecimal quantity,String unit,String location,String sourceReference,
        String notes,String status,java.time.LocalDateTime createdAt) {}
}
