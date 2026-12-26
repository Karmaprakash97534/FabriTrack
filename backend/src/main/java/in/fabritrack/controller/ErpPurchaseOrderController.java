package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
@RestController @RequestMapping("/api/erp/purchase-orders")
public class ErpPurchaseOrderController {
 private final ErpPurchaseOrderRepository orders; private final ErpPurchaseOrderLineRepository lines;
 private final ErpSupplierRepository suppliers; private final ErpMaterialRepository materials; private final ErpStockMovementRepository movements;
 private ErpCashTransactionRepository cashTransactions;
 public ErpPurchaseOrderController(ErpPurchaseOrderRepository orders,ErpPurchaseOrderLineRepository lines,ErpSupplierRepository suppliers,ErpMaterialRepository materials,ErpStockMovementRepository movements){
  this.orders=orders;this.lines=lines;this.suppliers=suppliers;this.materials=materials;this.movements=movements;
 }
 @Autowired public void setCashTransactions(ErpCashTransactionRepository repo){this.cashTransactions=repo;}
 @GetMapping public List<Map<String,Object>> list(){return orders.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();}
 @GetMapping("/{id}") public Map<String,Object> get(@PathVariable Long id){return view(requireOrder(id));}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) @Transactional
 public Map<String,Object> create(@RequestBody CreatePurchaseOrder request){
  if(request.supplierId==null)throw bad("Supplier is required");
  ErpSupplier supplier=suppliers.findById(request.supplierId).orElseThrow(()->missing("Supplier not found"));
  if(!supplier.active)throw bad("Inactive supplier cannot receive a new purchase order");
  if(request.expectedDate!=null&&request.expectedDate.isBefore(LocalDate.now()))throw bad("Expected date cannot be in the past");
  if(request.items==null||request.items.isEmpty()||request.items.size()>100)throw bad("Add between 1 and 100 purchase order items");
  ErpPurchaseOrder order=new ErpPurchaseOrder();order.poNumber="PO-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
  order.supplierId=supplier.id;order.expectedDate=request.expectedDate;order.notes=request.notes==null?null:request.notes.trim();
  if(order.notes!=null&&order.notes.length()>500)throw bad("Notes are limited to 500 characters");
  BigDecimal total=BigDecimal.ZERO;order=orders.save(order);Set<Long> seen=new HashSet<>();
  for(PurchaseItem item:request.items){
   if(item.materialId==null||!seen.add(item.materialId))throw bad("Each material must be selected once per purchase order");
   ErpMaterial material=materials.findById(item.materialId).orElseThrow(()->missing("Material not found: "+item.materialId));
   if(!material.active)throw bad("Inactive material cannot be ordered");
   BigDecimal qty=positive(item.quantity,"Quantity"),cost=nonNegative(item.unitCost,"Unit cost");
   ErpPurchaseOrderLine line=new ErpPurchaseOrderLine();line.purchaseOrderId=order.id;line.materialId=material.id;line.orderedQuantity=qty;line.unitCost=cost;
   lines.save(line);total=total.add(qty.multiply(cost));
  }
  order.totalAmount=total.setScale(2,RoundingMode.HALF_UP);return view(orders.save(order));
 }
 @PostMapping("/{id}/receive") @Transactional
 public Map<String,Object> receive(@PathVariable Long id,@RequestBody ReceiveItem request){
  ErpPurchaseOrder order=requireOrderForUpdate(id);
  if("CANCELLED".equals(order.status)||"RECEIVED".equals(order.status))throw conflict("This purchase order cannot receive more stock");
  if(request.lineId==null)throw bad("Purchase order line is required");
  ErpPurchaseOrderLine line=lines.findById(request.lineId).filter(x->x.purchaseOrderId.equals(order.id)).orElseThrow(()->missing("Purchase order line not found"));
  BigDecimal qty=positive(request.quantity,"Received quantity"),newReceived=line.receivedQuantity.add(qty);
  if(newReceived.compareTo(line.orderedQuantity)>0)throw conflict("Received quantity cannot exceed the ordered quantity");
  ErpMaterial material=materials.findByIdForUpdate(line.materialId).orElseThrow(()->missing("Material not found"));
  ErpStockMovement movement=new ErpStockMovement();movement.materialId=material.id;movement.quantityDelta=qty;movement.movementType="RECEIPT";
  movement.reason="Purchase order goods receipt";movement.reference=order.poNumber;movements.save(movement);
  line.receivedQuantity=newReceived;lines.save(line);
  List<ErpPurchaseOrderLine> all=lines.findByPurchaseOrderIdOrderByIdAsc(order.id);
  boolean complete=all.stream().allMatch(x->x.receivedQuantity.compareTo(x.orderedQuantity)>=0);
  boolean any=all.stream().anyMatch(x->x.receivedQuantity.signum()>0);
  order.status=complete?"RECEIVED":any?"PARTIALLY_RECEIVED":"ORDERED";orders.save(order);return view(order);
 }
 @PostMapping("/{id}/payments") @Transactional
 public Map<String,Object> paySupplier(@PathVariable Long id,@RequestBody SupplierPayment request){
  ErpPurchaseOrder order=requireOrderForUpdate(id);
  if("CANCELLED".equals(order.status))throw conflict("Cancelled purchase order cannot be paid");
  if(request.amount==null||request.amount.signum()<=0||request.amount.scale()>2||request.amount.precision()>14)throw bad("Payment must be positive with at most 2 decimal places");
  BigDecimal alreadyPaid=order.paidAmount==null?BigDecimal.ZERO:order.paidAmount;
  if(alreadyPaid.add(request.amount).compareTo(order.totalAmount)>0)throw conflict("Payment exceeds purchase order outstanding amount");
  String method=paymentMethod(request.paymentMethod);
  LocalDate date=request.paymentDate==null?LocalDate.now():request.paymentDate;
  if(date.isAfter(LocalDate.now()))throw bad("Payment date cannot be in the future");
  ErpSupplier supplier=suppliers.findById(order.supplierId).orElseThrow(()->missing("Supplier not found"));
  order.paidAmount=alreadyPaid.add(request.amount).setScale(2,RoundingMode.HALF_UP);
  order.paymentStatus=order.paidAmount.compareTo(order.totalAmount)==0?"PAID":"PARTIALLY_PAID";
  orders.save(order);
  ErpCashTransaction tx=new ErpCashTransaction();tx.direction="OUT";tx.sourceType="PURCHASE_ORDER";tx.sourceId=order.id;
  tx.counterparty=supplier.name;tx.description="Supplier payment for "+order.poNumber;tx.amount=request.amount.setScale(2,RoundingMode.HALF_UP);
  tx.paymentMethod=method;tx.transactionDate=date;tx.reference=trim(request.reference,80);cashTransactions.save(tx);
  return view(order);
 }
 @PostMapping("/{id}/cancel") @Transactional
 public Map<String,Object> cancel(@PathVariable Long id){
  ErpPurchaseOrder order=requireOrderForUpdate(id);
  if(lines.findByPurchaseOrderIdOrderByIdAsc(id).stream().anyMatch(x->x.receivedQuantity.signum()>0))throw conflict("A purchase order with received goods cannot be cancelled");
  if(order.paidAmount!=null&&order.paidAmount.signum()>0)throw conflict("A purchase order with supplier payments cannot be cancelled; record a refund or settlement first");
  if("RECEIVED".equals(order.status))throw conflict("Received order cannot be cancelled");
  order.status="CANCELLED";return view(orders.save(order));
 }
 private Map<String,Object> view(ErpPurchaseOrder order){
  Map<String,Object> result=new LinkedHashMap<>();result.put("id",order.id);result.put("poNumber",order.poNumber);result.put("supplierId",order.supplierId);
  result.put("status",order.status);result.put("expectedDate",order.expectedDate);result.put("notes",order.notes);result.put("totalAmount",order.totalAmount);
  BigDecimal paid=order.paidAmount==null?BigDecimal.ZERO:order.paidAmount;result.put("paidAmount",paid);result.put("paymentStatus",order.paymentStatus==null?(paid.signum()==0?"UNPAID":"PARTIALLY_PAID"):order.paymentStatus);result.put("outstandingAmount",order.totalAmount.subtract(paid));
  result.put("createdAt",order.createdAt);result.put("items",lines.findByPurchaseOrderIdOrderByIdAsc(order.id));return result;
 }
 private ErpPurchaseOrder requireOrder(Long id){return orders.findById(id).orElseThrow(()->missing("Purchase order not found"));}
 private ErpPurchaseOrder requireOrderForUpdate(Long id){return orders.findByIdForUpdate(id).orElseThrow(()->missing("Purchase order not found"));}
 private BigDecimal positive(BigDecimal v,String label){if(v==null||v.signum()<=0||v.scale()>3||v.precision()>14)throw bad(label+" must be positive with at most 3 decimal places");return v;}
 private BigDecimal nonNegative(BigDecimal v,String label){if(v==null||v.signum()<0||v.scale()>2||v.precision()>14)throw bad(label+" must be non-negative with at most 2 decimal places");return v;}
 private String paymentMethod(String v){String m=v==null?"CASH":v.trim().toUpperCase(Locale.ROOT);if(!Set.of("CASH","BANK","UPI","CHEQUE","CARD").contains(m))throw bad("Payment method must be CASH, BANK, UPI, CHEQUE or CARD");return m;}
 private String trim(String v,int max){if(v==null||v.isBlank())return null;if(v.trim().length()>max)throw bad("Reference is too long");return v.trim();}
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
 private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
 public static class CreatePurchaseOrder{public Long supplierId;public LocalDate expectedDate;public String notes;public List<PurchaseItem> items;}
 public static class PurchaseItem{public Long materialId;public BigDecimal quantity;public BigDecimal unitCost;}
 public static class ReceiveItem{public Long lineId;public BigDecimal quantity;}
 public static class SupplierPayment{public BigDecimal amount;public String paymentMethod;public LocalDate paymentDate;public String reference;}
}