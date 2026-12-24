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
class ErpInvoiceControllerTest{
 private ErpDispatchRepository dispatches; private ErpInvoiceRepository invoices; private ErpInvoiceController controller;
 @BeforeEach void setup(){dispatches=mock(ErpDispatchRepository.class); invoices=mock(ErpInvoiceRepository.class); controller=new ErpInvoiceController(dispatches,invoices);}
 @Test void createsIntraStateGstInvoice(){
  prepareCreate(); var saved=controller.create(3L,request());
  assertEquals(new BigDecimal("1000.00"),saved.taxableAmount); assertEquals(new BigDecimal("90.00"),saved.cgstAmount);
  assertEquals(new BigDecimal("90.00"),saved.sgstAmount); assertEquals(new BigDecimal("1180.00"),saved.totalAmount);
 }
 @Test void createsInterStateIgstInvoice(){
  prepareCreate(); var req=request(); req.taxType="INTER_STATE"; var saved=controller.create(3L,req);
  assertEquals(new BigDecimal("180.00"),saved.igstAmount); assertEquals(BigDecimal.ZERO,saved.cgstAmount);
 }
 @Test void preventsBillingAboveDispatchedQuantity(){
  when(dispatches.findById(3L)).thenReturn(Optional.of(dispatch())); ErpInvoice prior=new ErpInvoice(); prior.quantity=new BigDecimal("8.000");
  when(invoices.findByDispatchIdOrderByCreatedAtDesc(3L)).thenReturn(List.of(prior));
  var req=request(); req.quantity=new BigDecimal("3.000");
  assertThrows(ResponseStatusException.class,()->controller.create(3L,req)); verify(invoices,never()).save(any());
 }
 @Test void preventsOverpayment(){
  ErpInvoice invoice=new ErpInvoice(); invoice.id=7L; invoice.totalAmount=new BigDecimal("100.00"); invoice.paidAmount=new BigDecimal("80.00");
  when(invoices.findById(7L)).thenReturn(Optional.of(invoice)); var payment=new ErpInvoiceController.PaymentRequest(); payment.amount=new BigDecimal("30.00");
  assertThrows(ResponseStatusException.class,()->controller.recordPayment(7L,payment)); verify(invoices,never()).save(any());
 }
 @Test void rejectsGstRateWithMoreThanTwoDecimalPlacesWithoutArithmeticError(){
  when(dispatches.findById(3L)).thenReturn(Optional.of(dispatch())); var req=request(); req.gstRate=new BigDecimal("18.001");
  ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->controller.create(3L,req));
  assertEquals(400,ex.getStatusCode().value()); verify(invoices,never()).save(any());
 }
 @Test void rejectsUnsupportedGstRate(){
  when(dispatches.findById(3L)).thenReturn(Optional.of(dispatch())); var req=request(); req.gstRate=new BigDecimal("7.00");
  ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->controller.create(3L,req));
  assertEquals(400,ex.getStatusCode().value());
 }
 @Test void rejectsDuplicateInvoiceNumber(){
  when(dispatches.findById(3L)).thenReturn(Optional.of(dispatch())); when(invoices.existsByInvoiceNumberIgnoreCase("FT/2026/001")).thenReturn(true);
  ResponseStatusException ex=assertThrows(ResponseStatusException.class,()->controller.create(3L,request()));
  assertEquals(409,ex.getStatusCode().value()); verify(invoices,never()).save(any());
 }
 private void prepareCreate(){
  when(dispatches.findById(3L)).thenReturn(Optional.of(dispatch())); when(invoices.existsByInvoiceNumberIgnoreCase(anyString())).thenReturn(false);
  when(invoices.findByDispatchIdOrderByCreatedAtDesc(3L)).thenReturn(List.of());
  when(invoices.save(any(ErpInvoice.class))).thenAnswer(i->i.getArgument(0));
 }
 private ErpDispatch dispatch(){ErpDispatch d=new ErpDispatch(); d.id=3L; d.productionOrderId=5L; d.productCode="CHAIR-01";
  d.productName="Wooden Chair"; d.quantity=new BigDecimal("10.000"); d.unit="PCS"; d.customerName="Customer"; return d;}
 private ErpInvoiceController.InvoiceRequest request(){var r=new ErpInvoiceController.InvoiceRequest(); r.invoiceNumber="FT/2026/001";
  r.quantity=new BigDecimal("2.000"); r.unitPrice=new BigDecimal("500.00"); r.gstRate=new BigDecimal("18.00");
  r.taxType="INTRA_STATE"; r.invoiceDate=LocalDate.now(); return r;}
}