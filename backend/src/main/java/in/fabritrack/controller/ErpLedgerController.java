package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
@RestController
@RequestMapping("/api/erp/accounts")
public class ErpLedgerController {
 private final ErpInvoiceRepository invoices;
 private final ErpSupplierRepository suppliers;
 private final ErpPurchaseOrderRepository orders;
 private final ErpCashTransactionRepository transactions;
 public ErpLedgerController(ErpInvoiceRepository invoices,ErpSupplierRepository suppliers,ErpPurchaseOrderRepository orders,ErpCashTransactionRepository transactions){
  this.invoices=invoices;this.suppliers=suppliers;this.orders=orders;this.transactions=transactions;
 }
 @GetMapping("/customer-ledger")
 public Map<String,Object> customerLedger(@RequestParam String customer,@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to){
  String name=requiredName(customer,"Customer");validateRange(from,to);
  List<ErpInvoice> rows=invoices.findAll().stream().filter(x->x.customerName.equalsIgnoreCase(name))
   .filter(x->inRange(x.invoiceDate,from,to)).sorted(Comparator.comparing(x->x.invoiceDate)).toList();
  BigDecimal billed=sumInvoices(rows,x->x.totalAmount),received=sumInvoices(rows,x->x.paidAmount);
  Map<String,Object> result=new LinkedHashMap<>();result.put("customer",name);result.put("from",from);result.put("to",to);
  result.put("invoiceCount",rows.size());result.put("invoices",rows);result.put("totalBilled",money(billed));
  result.put("totalReceived",money(received));result.put("outstanding",money(billed.subtract(received)));return result;
 }
 @GetMapping("/supplier-ledger")
 public Map<String,Object> supplierLedger(@RequestParam Long supplierId){
  if(supplierId==null)throw bad("Supplier is required");
  ErpSupplier supplier=suppliers.findById(supplierId).orElseThrow(()->missing("Supplier not found"));
  List<ErpPurchaseOrder> rows=orders.findAll().stream().filter(x->supplierId.equals(x.supplierId))
   .sorted(Comparator.comparing(x->x.createdAt)).toList();
  BigDecimal ordered=rows.stream().filter(x->!"CANCELLED".equals(x.status)).map(x->x.totalAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal paid=rows.stream().map(x->x.paidAmount==null?BigDecimal.ZERO:x.paidAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
  Map<String,Object> result=new LinkedHashMap<>();result.put("supplierId",supplier.id);result.put("supplierName",supplier.name);
  result.put("purchaseOrderCount",rows.size());result.put("purchaseOrders",rows);result.put("totalPurchases",money(ordered));
  result.put("totalPaid",money(paid));result.put("outstanding",money(ordered.subtract(paid)));return result;
 }
 @GetMapping("/cash-book")
 public Map<String,Object> cashBook(@RequestParam LocalDate from,@RequestParam LocalDate to){
  validateRange(from,to);
  List<ErpCashTransaction> rows=transactions.findByTransactionDateBetweenOrderByTransactionDateAscCreatedAtAsc(from,to);
  BigDecimal incoming=rows.stream().filter(x->"IN".equals(x.direction)).map(x->x.amount).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal outgoing=rows.stream().filter(x->"OUT".equals(x.direction)).map(x->x.amount).reduce(BigDecimal.ZERO,BigDecimal::add);
  Map<String,Object> result=new LinkedHashMap<>();result.put("from",from);result.put("to",to);result.put("transactions",rows);
  result.put("transactionCount",rows.size());result.put("totalIn",money(incoming));result.put("totalOut",money(outgoing));
  result.put("netMovement",money(incoming.subtract(outgoing)));return result;
 }
 private String requiredName(String value,String label){if(value==null||value.isBlank()||value.trim().length()>140)throw bad(label+" name is required");return value.trim();}
 private void validateRange(LocalDate from,LocalDate to){if((from==null)!=(to==null)||from!=null&&from.isAfter(to))throw bad("Provide a valid from/to date range");}
 private boolean inRange(LocalDate date,LocalDate from,LocalDate to){return (from==null||!date.isBefore(from))&&(to==null||!date.isAfter(to));}
 private BigDecimal sumInvoices(List<ErpInvoice> rows,java.util.function.Function<ErpInvoice,BigDecimal> f){return rows.stream().map(f).reduce(BigDecimal.ZERO,BigDecimal::add);}
 private BigDecimal money(BigDecimal value){return value.setScale(2,RoundingMode.HALF_UP);}
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
}