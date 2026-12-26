package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@RestController @RequestMapping("/api/erp")
public class ErpController {
 private final ErpMaterialRepository materials;
 private final ErpStockMovementRepository movements;
 private final ErpSupplierRepository suppliers;
 private final ErpProductionOrderRepository orders;
 private final ErpJobCardRepository jobCards;
 private final WorkerRepository workers;
 public ErpController(ErpMaterialRepository m,ErpStockMovementRepository sm,ErpSupplierRepository s,ErpProductionOrderRepository o,ErpJobCardRepository j,WorkerRepository w){materials=m;movements=sm;suppliers=s;orders=o;jobCards=j;workers=w;}

 @GetMapping("/session") public Map<String,Object> session(Authentication authentication){
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("username",authentication.getName());
  result.put("roles",authentication.getAuthorities().stream().map(a->a.getAuthority()).sorted().toList());
  return result;
 }
 @GetMapping("/summary") public Map<String,Object> summary(){
  List<ErpMaterial> ms=materials.findAll(); List<ErpProductionOrder> os=orders.findAll();
  Map<String,Object> r=new LinkedHashMap<>(); r.put("materials",ms.size());
  r.put("lowStockItems",ms.stream().filter(m->stockOf(m).compareTo(m.reorderLevel)<=0).count());
  r.put("suppliers",suppliers.count()); r.put("productionOrders",os.size());
  r.put("openOrders",os.stream().filter(o->!Set.of("COMPLETED","CANCELLED").contains(o.status)).count());
  r.put("openJobCards",jobCards.findAll().stream().filter(j->Set.of("OPEN","IN_PROGRESS").contains(j.status)).count()); return r;
 }
 @GetMapping("/materials") public List<Map<String,Object>> listMaterials(){return materials.findAll().stream().map(this::materialView).toList();}
 @PostMapping("/materials") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> createMaterial(@RequestBody ErpMaterial x){
  if(blank(x.sku)||blank(x.name)||blank(x.businessUnit)||blank(x.category)||blank(x.unit))throw bad("SKU, name, business unit, category and unit are required");
  if(x.sku.length()>40||x.name.length()>140)throw bad("SKU or name is too long");
  if(materials.findBySkuIgnoreCase(x.sku.trim()).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"SKU already exists");
  x.id=null;x.sku=x.sku.trim().toUpperCase(Locale.ROOT);
  x.businessUnit=normalize(x.businessUnit,Set.of("FURNITURE","CARPENTRY","STEEL","ALUMINIUM","GENERAL"),"business unit");
  x.openingStock=nonNegative(x.openingStock,"opening stock");x.reorderLevel=nonNegative(x.reorderLevel,"reorder level");x.unitCost=nonNegative(x.unitCost,"unit cost");
  return materialView(materials.save(x));
 }
 @PostMapping("/materials/{id}/movements") @ResponseStatus(HttpStatus.CREATED) @Transactional
 public Map<String,Object> recordMovement(@PathVariable Long id,@RequestBody Map<String,String> b){
  ErpMaterial m=materials.findByIdForUpdate(id).orElseThrow(()->missing("Material not found"));
  BigDecimal q;try{q=new BigDecimal(b.getOrDefault("quantity",""));}catch(Exception e){throw bad("Enter a valid quantity");}
  if(q.signum()<=0||q.scale()>3||q.precision()>14)throw bad("Quantity must be positive with at most 3 decimal places");
  String type=normalize(b.getOrDefault("movementType",""),Set.of("RECEIPT","ISSUE","ADJUSTMENT"),"movement type");
  String reason=b.getOrDefault("reason","").trim();if(reason.isBlank()||reason.length()>240)throw bad("A reason of 1–240 characters is required");
  BigDecimal delta="ISSUE".equals(type)?q.negate():q;
  if("ADJUSTMENT".equals(type)){try{delta=new BigDecimal(b.getOrDefault("delta",""));}catch(Exception e){throw bad("Adjustment delta is required");}if(delta.signum()==0||delta.scale()>3||delta.precision()>14)throw bad("Adjustment must be non-zero with at most 3 decimal places");}
  if(stockOf(m).add(delta).signum()<0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Insufficient stock for this issue");
  ErpStockMovement mv=new ErpStockMovement();mv.materialId=id;mv.quantityDelta=delta;mv.movementType=type;mv.reason=reason;mv.reference=b.getOrDefault("reference","").trim();movements.save(mv);
  return materialView(m);
 }
 @GetMapping("/materials/{id}/movements") public List<ErpStockMovement> materialMovements(@PathVariable Long id){if(!materials.existsById(id))throw missing("Material not found");return movements.findByMaterialIdOrderByCreatedAtDesc(id);}
 @GetMapping("/suppliers") public List<ErpSupplier> listSuppliers(){return suppliers.findAll();}
 @PostMapping("/suppliers") @ResponseStatus(HttpStatus.CREATED) public ErpSupplier createSupplier(@RequestBody ErpSupplier x){
  if(blank(x.name))throw bad("Supplier name is required");
  if(x.name.length()>140||over(x.phone,25)||over(x.email,140)||over(x.address,180)||over(x.gstin,20))throw bad("Supplier details exceed allowed length");
  x.id=null;x.name=x.name.trim();x.active=true;return suppliers.save(x);
 }
 @GetMapping("/production-orders") public List<ErpProductionOrder> listOrders(){return orders.findAll();}
 @PostMapping("/production-orders") @ResponseStatus(HttpStatus.CREATED) public ErpProductionOrder createOrder(@RequestBody ErpProductionOrder x){
  if(blank(x.businessUnit)||blank(x.productName)||blank(x.customerName)||blank(x.unit)||x.quantity==null)throw bad("Business unit, product, customer, quantity and unit are required");
  x.businessUnit=normalize(x.businessUnit,Set.of("FURNITURE","CARPENTRY","STEEL","ALUMINIUM"),"business unit");
  if(x.quantity.signum()<=0||x.quantity.scale()>3||x.quantity.precision()>12)throw bad("Quantity must be positive with at most 3 decimal places");
  x.estimatedCost=nonNegative(x.estimatedCost,"estimated cost");
  if(x.targetDate!=null&&x.targetDate.isBefore(LocalDate.now()))throw bad("Target date cannot be in the past");
  x.id=null;x.orderNumber="FT-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);x.status="PLANNED";return orders.save(x);
 }
 @PutMapping("/production-orders/{id}/status") @Transactional public ErpProductionOrder updateOrderStatus(@PathVariable Long id,@RequestBody Map<String,String>b){
  ErpProductionOrder x=orders.findByIdForUpdate(id).orElseThrow(()->missing("Production order not found"));
  String next=normalize(b.getOrDefault("status",""),Set.of("PLANNED","IN_PROGRESS","ON_HOLD","COMPLETED","CANCELLED"),"production status");
  if(next.equals(x.status)) return x;
  boolean allowed=switch(x.status){
   case "PLANNED" -> Set.of("IN_PROGRESS","CANCELLED").contains(next);
   case "IN_PROGRESS" -> Set.of("ON_HOLD","COMPLETED").contains(next);
   case "ON_HOLD" -> Set.of("IN_PROGRESS").contains(next);
   default -> false;
  };
  if(!allowed) throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid production order status transition: "+x.status+" -> "+next);
  x.status=next;return orders.save(x);
 }
 @GetMapping("/job-cards") public List<ErpJobCard> listJobCards(){return jobCards.findAll();}
 @PostMapping("/job-cards") @ResponseStatus(HttpStatus.CREATED) public ErpJobCard createJobCard(@RequestBody ErpJobCard x){
  ErpProductionOrder o=orders.findById(x.productionOrderId==null?-1L:x.productionOrderId).orElseThrow(()->missing("Production order not found"));
  if(blank(x.stage)||x.stage.length()>60||x.plannedQuantity==null||x.plannedQuantity.signum()<=0)throw bad("Stage and a positive planned quantity are required");
  if(x.plannedQuantity.compareTo(o.quantity)>0)throw bad("Job card quantity cannot exceed production order quantity");
  if(x.assignedWorkerId!=null&&!workers.existsById(x.assignedWorkerId))throw bad("Assigned worker was not found");
  x.id=null;x.completedQuantity=BigDecimal.ZERO;x.status="OPEN";return jobCards.save(x);
 }
 @PutMapping("/job-cards/{id}/progress") public ErpJobCard updateJobProgress(@PathVariable Long id,@RequestBody Map<String,String>b){
  ErpJobCard x=jobCards.findById(id).orElseThrow(()->missing("Job card not found"));BigDecimal q;
  try{q=new BigDecimal(b.getOrDefault("completedQuantity",""));}catch(Exception e){throw bad("Enter completed quantity");}
  if(q.signum()<0||q.compareTo(x.plannedQuantity)>0||q.scale()>3)throw bad("Completed quantity must be between zero and planned quantity");
  x.completedQuantity=q;x.status=q.compareTo(x.plannedQuantity)==0?"COMPLETED":q.signum()>0?"IN_PROGRESS":"OPEN";return jobCards.save(x);
 }
 private Map<String,Object> materialView(ErpMaterial m){
  BigDecimal stock=stockOf(m);Map<String,Object> r=new LinkedHashMap<>();r.put("id",m.id);r.put("sku",m.sku);r.put("name",m.name);r.put("businessUnit",m.businessUnit);r.put("category",m.category);r.put("unit",m.unit);r.put("currentStock",stock);r.put("reorderLevel",m.reorderLevel);r.put("unitCost",m.unitCost);r.put("lowStock",stock.compareTo(m.reorderLevel)<=0);r.put("active",m.active);return r;
 }
 private BigDecimal stockOf(ErpMaterial m){return movements.findByMaterialIdOrderByCreatedAtDesc(m.id).stream().map(v->v.quantityDelta).reduce(m.openingStock,BigDecimal::add).setScale(3,RoundingMode.HALF_UP);}
 private BigDecimal nonNegative(BigDecimal v,String label){BigDecimal n=v==null?BigDecimal.ZERO:v;if(n.signum()<0||n.scale()>3||n.precision()>14)throw bad(label+" must be non-negative and have at most 3 decimal places");return n;}
 private String normalize(String v,Set<String>a,String label){String n=v==null?"":v.trim().toUpperCase(Locale.ROOT);if(!a.contains(n))throw bad("Invalid "+label+". Allowed: "+String.join(", ",a));return n;}
 private boolean blank(String s){return s==null||s.trim().isEmpty();}private boolean over(String s,int n){return s!=null&&s.length()>n;}
 private ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}private ResponseStatusException missing(String s){return new ResponseStatusException(HttpStatus.NOT_FOUND,s);}
}