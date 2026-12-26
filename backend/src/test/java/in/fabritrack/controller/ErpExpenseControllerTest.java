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
class ErpExpenseControllerTest {
 private ErpExpenseRepository expenses; private ErpInvoiceRepository invoices; private ErpExpenseController controller;
 @BeforeEach void setup(){expenses=mock(ErpExpenseRepository.class);invoices=mock(ErpInvoiceRepository.class);controller=new ErpExpenseController(expenses,invoices);}
 @Test void createsExpense(){
  when(expenses.save(any(ErpExpense.class))).thenAnswer(i->i.getArgument(0));
  var request=request(); ErpExpense saved=controller.create(request);
  assertEquals("MATERIAL",saved.category); assertEquals(new BigDecimal("1250.50"),saved.amount); assertEquals("UNPAID",saved.paymentStatus);
 }
 @Test void rejectsUnknownCategory(){
  var request=request(); request.category="GAMBLING";
  assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.create(request)).getStatusCode().value());
  verify(expenses,never()).save(any());
 }
 @Test void rejectsFutureExpenseDate(){
  var request=request(); request.expenseDate=LocalDate.now().plusDays(1);
  assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.create(request)).getStatusCode().value());
 }
 @Test void preventsOverpayment(){
  ErpExpense expense=new ErpExpense(); expense.id=4L; expense.amount=new BigDecimal("100.00"); expense.paidAmount=new BigDecimal("70.00");
  when(expenses.findById(4L)).thenReturn(Optional.of(expense)); var payment=new ErpExpenseController.PaymentRequest(); payment.amount=new BigDecimal("40.00");
  assertEquals(409,assertThrows(ResponseStatusException.class,()->controller.recordPayment(4L,payment)).getStatusCode().value());
  verify(expenses,never()).save(any());
 }
 @Test void summarizesSalesExpensesAndOutstandingBalances(){
  LocalDate from=LocalDate.of(2026,1,1),to=LocalDate.of(2026,1,31);
  ErpExpense e=new ErpExpense(); e.category="LABOUR";e.amount=new BigDecimal("300.00");e.paidAmount=new BigDecimal("200.00");
  ErpInvoice invoice=new ErpInvoice();invoice.taxableAmount=new BigDecimal("1000.00");invoice.totalAmount=new BigDecimal("1180.00");invoice.paidAmount=new BigDecimal("600.00");
  when(expenses.findByExpenseDateBetweenOrderByExpenseDateAsc(from,to)).thenReturn(List.of(e));
  when(invoices.findByInvoiceDateBetweenOrderByInvoiceDateAsc(from,to)).thenReturn(List.of(invoice));
  Map<String,Object> summary=controller.summary(from,to);
  assertEquals(new BigDecimal("1000.00"),summary.get("invoicedSalesExcludingGst"));
  assertEquals(new BigDecimal("180.00"),summary.get("gstCharged"));
  assertEquals(new BigDecimal("1180.00"),summary.get("grossInvoiceTotal"));
  assertEquals(new BigDecimal("600.00"),summary.get("customerCollections"));
  assertEquals(new BigDecimal("300.00"),summary.get("totalExpenses"));
  assertEquals(new BigDecimal("100.00"),summary.get("outstandingExpenses"));
  assertEquals(new BigDecimal("700.00"),summary.get("operatingSurplusBeforeUnrecordedCosts"));
 }
 private ErpExpenseController.ExpenseRequest request(){var r=new ErpExpenseController.ExpenseRequest();r.category="material";r.description="Steel sheets";r.payeeName="ABC Supplier";r.amount=new BigDecimal("1250.50");r.expenseDate=LocalDate.now();return r;}
}