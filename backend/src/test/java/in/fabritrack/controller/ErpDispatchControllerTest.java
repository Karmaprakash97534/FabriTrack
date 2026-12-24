package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ErpDispatchControllerTest {
 private ErpProductionOrderRepository orders;
 private ErpFinishedGoodsMovementRepository goods;
 private ErpDispatchRepository dispatches;
 private ErpDispatchController controller;
 @BeforeEach void setup(){
  orders=mock(ErpProductionOrderRepository.class); goods=mock(ErpFinishedGoodsMovementRepository.class);
  dispatches=mock(ErpDispatchRepository.class); controller=new ErpDispatchController(orders,goods,dispatches);
 }
 @Test void dispatchCreatesRecordAndReducesFinishedStock(){
  ErpProductionOrder order=order(); when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
  ErpFinishedGoodsMovement receipt=new ErpFinishedGoodsMovement(); receipt.productCode="TABLE-01";
  receipt.movementType="RECEIPT"; receipt.quantityDelta=new BigDecimal("10.000");
  when(goods.findByProductionOrderIdOrderByCreatedAtDesc(4L)).thenReturn(List.of(receipt));
  when(dispatches.findByProductionOrderIdOrderByDispatchDateDesc(4L)).thenReturn(List.of());
  when(dispatches.save(any(ErpDispatch.class))).thenAnswer(i->i.getArgument(0));
  var req=request(); var result=controller.create(4L,req);
  assertEquals(new BigDecimal("3.000"),result.quantity);
  verify(goods).save(argThat(m->m.quantityDelta.compareTo(new BigDecimal("-3.000"))==0 && "DISPATCH".equals(m.movementType)));
 }
 @Test void rejectsDispatchAboveAvailableFinishedGoods(){
  when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order()));
  ErpFinishedGoodsMovement receipt=new ErpFinishedGoodsMovement(); receipt.productCode="TABLE-01";
  receipt.movementType="RECEIPT"; receipt.quantityDelta=new BigDecimal("2.000");
  when(goods.findByProductionOrderIdOrderByCreatedAtDesc(4L)).thenReturn(List.of(receipt));
  when(dispatches.findByProductionOrderIdOrderByDispatchDateDesc(4L)).thenReturn(List.of());
  var req=request(); req.quantity=new BigDecimal("3.000");
  assertThrows(ResponseStatusException.class,()->controller.create(4L,req));
  verify(dispatches,never()).save(any()); verify(goods,never()).save(any());
 }
 private ErpProductionOrder order(){
  ErpProductionOrder o=new ErpProductionOrder(); o.id=4L; o.orderNumber="FT-00004";
  o.productName="Dining Table"; o.businessUnit="FURNITURE"; o.quantity=new BigDecimal("10.000");
  o.unit="PCS"; o.status="COMPLETED"; return o;
 }
 private ErpDispatchController.DispatchRequest request(){
  var r=new ErpDispatchController.DispatchRequest(); r.productCode="TABLE-01"; r.quantity=new BigDecimal("3.000");
  r.customerName="Test Customer"; r.transporter="Local Transport"; r.dispatchDate=LocalDate.now(); return r;
 }
 @Test void preventsDispatchingMoreThanRemainingAfterEarlierDispatches(){
  when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order()));
  ErpFinishedGoodsMovement receipt=new ErpFinishedGoodsMovement(); receipt.productCode="TABLE-01";
  receipt.movementType="RECEIPT"; receipt.quantityDelta=new BigDecimal("10.000");
  when(goods.findByProductionOrderIdOrderByCreatedAtDesc(4L)).thenReturn(List.of(receipt));
  ErpDispatch earlier=new ErpDispatch(); earlier.productCode="TABLE-01"; earlier.quantity=new BigDecimal("8.000");
  when(dispatches.findByProductionOrderIdOrderByDispatchDateDesc(4L)).thenReturn(List.of(earlier));
  var req=request(); req.quantity=new BigDecimal("3.000");
  assertThrows(ResponseStatusException.class,()->controller.create(4L,req));
  verify(dispatches,never()).save(any()); verify(goods,never()).save(any());
 }
 @Test void rejectsDispatchForProductWithoutFinishedGoodsReceipt(){
  when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order()));
  when(goods.findByProductionOrderIdOrderByCreatedAtDesc(4L)).thenReturn(List.of());
  when(dispatches.findByProductionOrderIdOrderByDispatchDateDesc(4L)).thenReturn(List.of());
  assertThrows(ResponseStatusException.class,()->controller.create(4L,request()));
  verify(dispatches,never()).save(any()); verify(goods,never()).save(any());
 }
 @Test void rejectsFutureDispatchDate(){
  when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order()));
  var req=request(); req.dispatchDate=LocalDate.now().plusDays(1);
  assertThrows(ResponseStatusException.class,()->controller.create(4L,req));
  verify(dispatches,never()).save(any()); verify(goods,never()).save(any());
 }
 @Test void rejectsCustomerNameLongerThanDatabaseColumnLimit(){
  when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order()));
  var req=request(); req.customerName="C".repeat(121);
  assertThrows(ResponseStatusException.class,()->controller.create(4L,req));
  verify(dispatches,never()).save(any()); verify(goods,never()).save(any());
 }
}
