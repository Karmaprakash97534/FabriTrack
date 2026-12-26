package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.*;
import java.util.*;
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
 private final InventoryMaterialRepository materials;
 private final InventoryWarehouseRepository warehouses;
 private final StockMovementRepository movements;
 public InventoryController(InventoryMaterialRepository m,InventoryWarehouseRepository w,StockMovementRepository s){materials=m;warehouses=w;movements=s;}
 public record MaterialRequest(@NotBlank @Size(max=40) String sku,@NotBlank @Size(max=160) String name,@NotBlank @Size(max=30) String unit,@Size(max=80) String category,@NotNull @DecimalMin("0.000") @Digits(integer=11,fraction=3) BigDecimal reorderLevel){}
 public record WarehouseRequest(@NotBlank @Size(max=30) String code,@NotBlank @Size(max=120) String name,@Size(max=180) String location){}
 public record MovementRequest(@NotNull @Positive Long materialId,@NotNull @Positive Long warehouseId,@NotBlank String movementType,@NotNull @DecimalMin("0.001") @Digits(integer=11,fraction=3) BigDecimal quantity,@Size(max=160) String reference,@Size(max=500) String notes){}
 @GetMapping("/materials") public List<InventoryMaterial> materials(){return materials.findAll();}
 @PostMapping("/materials") @ResponseStatus(HttpStatus.CREATED)
 public InventoryMaterial createMaterial(@Valid @RequestBody MaterialRequest r){
  String sku=r.sku().trim().toUpperCase(Locale.ROOT);
  if(materials.existsBySkuIgnoreCase(sku)) throw new ResponseStatusException(HttpStatus.CONFLICT,"SKU already exists");
  InventoryMaterial m=new InventoryMaterial();m.sku=sku;m.name=r.name().trim();m.unit=r.unit().trim();m.category=clean(r.category());m.reorderLevel=r.reorderLevel().setScale(3,RoundingMode.HALF_UP);return materials.save(m);
 }
 @GetMapping("/warehouses") public List<InventoryWarehouse> warehouses(){return warehouses.findAll();}
 @PostMapping("/warehouses") @ResponseStatus(HttpStatus.CREATED)
 public InventoryWarehouse createWarehouse(@Valid @RequestBody WarehouseRequest r){
  String code=r.code().trim().toUpperCase(Locale.ROOT);
  if(warehouses.existsByCodeIgnoreCase(code)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Warehouse code already exists");
  InventoryWarehouse w=new InventoryWarehouse();w.code=code;w.name=r.name().trim();w.location=clean(r.location());return warehouses.save(w);
 }
 @GetMapping("/stock") public List<Map<String,Object>> stock(){
  List<Map<String,Object>> rows=new ArrayList<>();
  List<InventoryWarehouse> allWarehouses=warehouses.findAll();
  for(InventoryMaterial m:materials.findAll()) for(InventoryWarehouse w:allWarehouses){
   BigDecimal balance=movements.getBalance(m.id,w.id);Map<String,Object> row=new LinkedHashMap<>();
   row.put("materialId",m.id);row.put("sku",m.sku);row.put("materialName",m.name);row.put("unit",m.unit);row.put("warehouseId",w.id);row.put("warehouse",w.name);row.put("quantity",balance);row.put("reorderLevel",m.reorderLevel);row.put("lowStock",balance.compareTo(m.reorderLevel)<=0);rows.add(row);
  }return rows;
 }
 @GetMapping("/movements") public List<StockMovement> movements(){return movements.findTop200ByOrderByCreatedAtDesc();}
 @PostMapping("/movements") @ResponseStatus(HttpStatus.CREATED) @Transactional
 public StockMovement recordMovement(@Valid @RequestBody MovementRequest r){
  String type=r.movementType().trim().toUpperCase(Locale.ROOT);
  if(!Set.of("IN","OUT").contains(type)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Movement type must be IN or OUT");
  InventoryMaterial m=materials.findByIdForUpdate(r.materialId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Material not found"));
  InventoryWarehouse w=warehouses.findById(r.warehouseId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Warehouse not found"));
  if(!m.active||!w.active) throw new ResponseStatusException(HttpStatus.CONFLICT,"Inactive material or warehouse cannot receive stock movements");
  BigDecimal qty=r.quantity().setScale(3,RoundingMode.HALF_UP),balance=movements.getBalance(m.id,w.id);
  if("OUT".equals(type)&&balance.compareTo(qty)<0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient stock. Available: "+balance);
  StockMovement s=new StockMovement();s.materialId=m.id;s.warehouseId=w.id;s.movementType=type;s.quantity=qty;s.reference=clean(r.reference());s.notes=clean(r.notes());return movements.save(s);
 }
 private static String clean(String s){return s==null||s.isBlank()?null:s.trim();}
}