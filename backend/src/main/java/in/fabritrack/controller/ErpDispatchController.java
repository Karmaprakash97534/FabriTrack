package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
@RestController
@RequestMapping("/api/erp")
public class ErpDispatchController {
 private final ErpProductionOrderRepository orders;
 private final ErpFinishedGoodsMovementRepository goods;
 private final ErpDispatchRepository dispatches;
 public ErpDispatchController(ErpProductionOrderRepository orders, ErpFinishedGoodsMovementRepository goods, ErpDispatchRepository dispatches) {
  this.orders=orders; this.goods=goods; this.dispatches=dispatches;
 }
 @PostMapping("/production-orders/{orderId}/dispatches")
 @ResponseStatus(HttpStatus.CREATED)
 @Transactional
 public ErpDispatch create(@PathVariable Long orderId,@RequestBody DispatchRequest request) {
  ErpProductionOrder order=orders.findByIdForUpdate(orderId).orElseThrow(()->missing("Production order not found"));
  if(!"COMPLETED".equals(order.status)) throw conflict("Only completed production orders can be dispatched");
  if(request.productCode==null || request.productCode.isBlank() || request.quantity==null || request.quantity.signum()<=0
    || request.quantity.scale()>3 || request.quantity.precision()>14 || request.dispatchDate==null
    || request.dispatchDate.isAfter(LocalDate.now()) || request.customerName==null || request.customerName.isBlank())
   throw bad("Product code, positive quantity, valid dispatch date and customer are required");
  String code=request.productCode.trim().toUpperCase(Locale.ROOT);
  if(!code.matches("[A-Z0-9._-]{2,60}")) throw bad("Invalid product code");
  BigDecimal received=goods.findByProductionOrderIdOrderByCreatedAtDesc(orderId).stream()
   .filter(x->"RECEIPT".equals(x.movementType) && code.equalsIgnoreCase(x.productCode))
   .map(x->x.quantityDelta).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal sent=dispatches.findByProductionOrderIdOrderByDispatchDateDesc(orderId).stream()
   .filter(x->code.equalsIgnoreCase(x.productCode)).map(x->x.quantity).reduce(BigDecimal.ZERO,BigDecimal::add);
  if(received.subtract(sent).compareTo(request.quantity)<0) throw conflict("Dispatch quantity exceeds available finished goods");
  if(request.customerName.trim().length()>120) throw bad("Customer name cannot exceed 120 characters");
  if(request.transporter!=null && request.transporter.trim().length()>120) throw bad("Transporter name is too long");
  if(request.trackingNumber!=null && request.trackingNumber.trim().length()>100) throw bad("Tracking number is too long");
  if(request.notes!=null && request.notes.trim().length()>500) throw bad("Notes cannot exceed 500 characters");
  ErpDispatch d=new ErpDispatch();
  d.productionOrderId=orderId; d.productCode=code; d.productName=order.productName; d.quantity=request.quantity;
  d.unit=order.unit; d.customerName=request.customerName.trim(); d.transporter=request.transporter==null?"":request.transporter.trim();
  d.trackingNumber=request.trackingNumber==null?"":request.trackingNumber.trim(); d.dispatchDate=request.dispatchDate;
  d.status="DISPATCHED"; d.reference="DSP:"+order.orderNumber+":"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
  d.notes=request.notes==null?"":request.notes.trim();
  dispatches.save(d);
  ErpFinishedGoodsMovement m=new ErpFinishedGoodsMovement();
  m.productionOrderId=orderId; m.productCode=code; m.productName=order.productName; m.businessUnit=order.businessUnit;
  m.quantityDelta=request.quantity.negate(); m.unit=order.unit; m.movementType="DISPATCH"; m.reference=d.reference;
  m.notes="Dispatch to "+d.customerName; goods.save(m);
  return d;
 }
 @GetMapping("/dispatches") public List<ErpDispatch> all(){return dispatches.findAll();}
 @GetMapping("/production-orders/{orderId}/dispatches")
 public List<ErpDispatch> byOrder(@PathVariable Long orderId){
  if(!orders.existsById(orderId)) throw missing("Production order not found");
  return dispatches.findByProductionOrderIdOrderByDispatchDateDesc(orderId);
 }
 public static class DispatchRequest {
  public String productCode; public BigDecimal quantity; public String customerName;
  public String transporter; public String trackingNumber; public LocalDate dispatchDate; public String notes;
 }
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
 private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}