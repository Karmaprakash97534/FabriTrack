package in.fabritrack.controller;
import in.fabritrack.model.ErpExpense;
import in.fabritrack.model.ErpCashTransaction;
import in.fabritrack.model.ErpInvoice;
import in.fabritrack.repo.ErpExpenseRepository;
import in.fabritrack.repo.ErpCashTransactionRepository;
import in.fabritrack.repo.ErpInvoiceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
@RestController
@RequestMapping("/api/erp")
public class ErpExpenseController {
 private static final Set<String> CATEGORIES=Set.of("MATERIAL","LABOUR","TRANSPORT","UTILITIES","RENT","MAINTENANCE","OTHER");
 private final ErpExpenseRepository expenses;
 private final ErpInvoiceRepository invoices;
 private ErpCashTransactionRepository cashTransactions;
 public ErpExpenseController(ErpExpenseRepository expenses,ErpInvoiceRepository invoices){this.expenses=expenses;this.invoices=invoices;}
 @Autowired public void setCashTransactions(ErpCashTransactionRepository repo){this.cashTransactions=repo;}

 @PostMapping("/expenses") @ResponseStatus(HttpStatus.CREATED)
 public ErpExpense create(@RequestBody ExpenseRequest request){
  if(request.category==null || !CATEGORIES.contains(request.category.trim().toUpperCase(Locale.ROOT))
    || request.description==null || request.description.isBlank() || request.description.trim().length()>180
    || request.amount==null || request.amount.signum()<=0 || request.amount.scale()>2 || request.amount.precision()>14
    || request.expenseDate==null || request.expenseDate.isAfter(LocalDate.now()))
   throw bad("Valid category, description, positive amount and expense date are required");
  if(request.payeeName!=null && request.payeeName.trim().length()>140) throw bad("Payee name cannot exceed 140 characters");
  if(request.reference!=null && request.reference.trim().length()>60) throw bad("Reference cannot exceed 60 characters");
  if(request.notes!=null && request.notes.trim().length()>500) throw bad("Notes cannot exceed 500 characters");
  ErpExpense expense=new ErpExpense(); expense.category=request.category.trim().toUpperCase(Locale.ROOT);
  expense.description=request.description.trim(); expense.payeeName=blankToNull(request.payeeName);
  expense.reference=blankToNull(request.reference); expense.amount=request.amount.setScale(2,RoundingMode.UNNECESSARY);
  expense.paidAmount=BigDecimal.ZERO.setScale(2); expense.paymentStatus="UNPAID";
  expense.expenseDate=request.expenseDate; expense.notes=request.notes==null?"":request.notes.trim();
  return expenses.save(expense);
 }

 @PostMapping("/expenses/{expenseId}/payments") @Transactional
 public ErpExpense recordPayment(@PathVariable Long expenseId,@RequestBody PaymentRequest request){
  ErpExpense expense=expenses.findById(expenseId).orElseThrow(()->missing("Expense not found"));
  if(request.amount==null || request.amount.signum()<=0 || request.amount.scale()>2 || request.amount.precision()>14)
   throw bad("Payment amount must be positive with at most 2 decimal places");
  if(expense.paidAmount.add(request.amount).compareTo(expense.amount)>0)
   throw conflict("Payment cannot exceed expense outstanding amount");
  expense.paidAmount=expense.paidAmount.add(request.amount).setScale(2,RoundingMode.HALF_UP);
  expense.paymentStatus=expense.paidAmount.compareTo(expense.amount)==0?"PAID":"PARTIALLY_PAID";
  ErpExpense saved=expenses.save(expense);
  LocalDate date=request.paymentDate==null?LocalDate.now():request.paymentDate;
  if(date.isAfter(LocalDate.now()))throw bad("Payment date cannot be in the future");
  ErpCashTransaction tx=new ErpCashTransaction();tx.direction="OUT";tx.sourceType="EXPENSE";tx.sourceId=expense.id;
  tx.counterparty=expense.payeeName==null?expense.category:expense.payeeName;tx.description="Expense payment: "+expense.description;
  tx.amount=request.amount.setScale(2,RoundingMode.HALF_UP);tx.paymentMethod=paymentMethod(request.paymentMethod);
  tx.transactionDate=date;tx.reference=trim(request.reference,80);cashTransactions.save(tx);
  return saved;
 }

 @GetMapping("/expenses")
 public List<ErpExpense> list(@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to){
  if((from==null)!=(to==null)) throw bad("Provide both from and to dates");
  if(from==null) return expenses.findAll();
  validateRange(from,to); return expenses.findByExpenseDateBetweenOrderByExpenseDateAsc(from,to);
 }

 @GetMapping("/accounts/summary")
 public Map<String,Object> summary(@RequestParam LocalDate from,@RequestParam LocalDate to){
  validateRange(from,to);
  List<ErpExpense> expenseRows=expenses.findByExpenseDateBetweenOrderByExpenseDateAsc(from,to);
  List<ErpInvoice> invoiceRows=invoices.findByInvoiceDateBetweenOrderByInvoiceDateAsc(from,to);
  BigDecimal totalExpenses=sumExpenses(expenseRows,x->x.amount);
  BigDecimal paidExpenses=sumExpenses(expenseRows,x->x.paidAmount);
  BigDecimal invoicedSales=invoiceRows.stream().map(x->x.taxableAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal grossInvoices=invoiceRows.stream().map(x->x.totalAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal taxCharged=grossInvoices.subtract(invoicedSales);
  BigDecimal collections=invoiceRows.stream().map(x->x.paidAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  Map<String,BigDecimal> byCategory=new TreeMap<>();
  for(ErpExpense row:expenseRows) byCategory.merge(row.category,row.amount,BigDecimal::add);
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("from",from); result.put("to",to); result.put("invoiceCount",invoiceRows.size());
  result.put("expenseCount",expenseRows.size()); result.put("invoicedSalesExcludingGst",money(invoicedSales));
  result.put("gstCharged",money(taxCharged)); result.put("grossInvoiceTotal",money(grossInvoices));
  result.put("customerCollections",money(collections)); result.put("outstandingReceivables",money(grossInvoices.subtract(collections)));
  result.put("totalExpenses",money(totalExpenses)); result.put("paidExpenses",money(paidExpenses));
  result.put("outstandingExpenses",money(totalExpenses.subtract(paidExpenses)));
  result.put("operatingSurplusBeforeUnrecordedCosts",money(invoicedSales.subtract(totalExpenses)));
  result.put("expensesByCategory",byCategory); return result;
 }

 public static class ExpenseRequest {public String category; public String description; public String payeeName; public String reference; public BigDecimal amount; public LocalDate expenseDate; public String notes;}
 public static class PaymentRequest {public BigDecimal amount;public String paymentMethod;public LocalDate paymentDate;public String reference;}
 private String paymentMethod(String value){String m=value==null?"CASH":value.trim().toUpperCase(Locale.ROOT);if(!Set.of("CASH","BANK","UPI","CHEQUE","CARD").contains(m))throw bad("Payment method must be CASH, BANK, UPI, CHEQUE or CARD");return m;}
 private String trim(String value,int max){if(value==null||value.isBlank())return null;if(value.trim().length()>max)throw bad("Reference is too long");return value.trim();}
 private void validateRange(LocalDate from,LocalDate to){if(from==null||to==null||from.isAfter(to))throw bad("Valid from and to dates are required");}
 private BigDecimal sumExpenses(List<ErpExpense> rows,java.util.function.Function<ErpExpense,BigDecimal> field){return rows.stream().map(field).reduce(BigDecimal.ZERO,BigDecimal::add);}
 private BigDecimal money(BigDecimal value){return value.setScale(2,RoundingMode.HALF_UP);}
 private String blankToNull(String value){return value==null||value.isBlank()?null:value.trim();}
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
 private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}