package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ErpLedgerControllerTest {
 private ErpInvoiceRepository invoices; private ErpSupplierRepository suppliers; private ErpPurchaseOrderRepository orders;
 private ErpCashTransactionRepository transactions; private ErpLedgerController controller;
 @BeforeEach void setup(){invoices=mock(ErpInvoiceRepository.class);suppliers=mock(ErpSupplierRepository.class);orders=mock(ErpPurchaseOrderRepository.class);
  transactions=mock(ErpCashTransactionRepository.class);controller=new ErpLedgerController(invoices,suppliers,orders,transactions);}
 @Test void customerLedgerCalculatesOutstandingBalance(){
  ErpInvoice invoice=new ErpInvoice();invoice.customerName="ABC Furniture";invoice.invoiceDate=LocalDate.of(2026,1,10);
  invoice.totalAmount=new BigDecimal("1180.00");invoice.paidAmount=new BigDecimal("500.00");
  when(invoices.findAll()).thenReturn(List.of(invoice));
  Map<String,Object> result=controller.customerLedger("abc furniture",null,null);
  assertEquals(new BigDecimal("1180.00"),result.get("totalBilled"));
  assertEquals(new BigDecimal("500.00"),result.get("totalReceived"));
  assertEquals(new BigDecimal("680.00"),result.get("outstanding"));
 }
 @Test void cashBookCalculatesIncomingAndOutgoing(){
  LocalDate from=LocalDate.of(2026,1,1),to=LocalDate.of(2026,1,31);
  ErpCashTransaction in=new ErpCashTransaction();in.direction="IN";in.amount=new BigDecimal("1000.00");
  ErpCashTransaction out=new ErpCashTransaction();out.direction="OUT";out.amount=new BigDecimal("350.00");
  when(transactions.findByTransactionDateBetweenOrderByTransactionDateAscCreatedAtAsc(from,to)).thenReturn(List.of(in,out));
  Map<String,Object> result=controller.cashBook(from,to);
  assertEquals(new BigDecimal("1000.00"),result.get("totalIn"));
  assertEquals(new BigDecimal("350.00"),result.get("totalOut"));
  assertEquals(new BigDecimal("650.00"),result.get("netMovement"));
 }
}