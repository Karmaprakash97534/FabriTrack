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
@RestController
@RequestMapping("/api/erp")
public class ErpInvoiceController {
 private static final Set<BigDecimal> GST_RATES=Set.of(new BigDecimal("0.00"),new BigDecimal("5.00"),new BigDecimal("12.00"),new BigDecimal("18.00"),new BigDecimal("28.00"));
 private final ErpDispatchRepository dispatches;
 private final ErpInvoiceRepository invoices;
 private ErpCashTransactionRepository cashTransactions;
 public ErpInvoiceController(ErpDispatchRepository dispatches,ErpInvoiceRepository invoices){this.dispatches=dispatches;this.invoices=invoices;}
 @Autowired public void setCashTransactions(ErpCashTransactionRepository repo){this.cashTransactions=repo;}

 @PostMapping("/dispatches/{dispatchId}/invoices")
 @ResponseStatus(HttpStatus.CREATED)
 @Transactional
 public ErpInvoice create(@PathVariable Long dispatchId,@RequestBody InvoiceRequest request){
  ErpDispatch dispatch=dispatches.findById(dispatchId).orElseThrow(()->missing("Dispatch not found"));
  if(request.invoiceNumber==null || !request.invoiceNumber.trim().matches("[A-Za-z0-9/-]{3,40}")
    || request.quantity==null || request.quantity.signum()<=0 || request.quantity.scale()>3 || request.quantity.precision()>14
    || request.unitPrice==null || request.unitPrice.signum()<0 || request.unitPrice.scale()>2 || request.unitPrice.precision()>14
    || request.gstRate==null || request.gstRate.scale()>2 || request.gstRate.precision()>5
    || request.taxType==null || !Set.of("INTRA_STATE","INTER_STATE").contains(request.taxType)
    || request.invoiceDate==null || request.invoiceDate.isAfter(LocalDate.now()))
   throw bad("Valid invoice number, quantity, price, GST rate, tax type and invoice date are required");
  BigDecimal normalizedRate=request.gstRate.setScale(2,RoundingMode.UNNECESSARY);
  if(!GST_RATES.contains(normalizedRate)) throw bad("GST rate must be 0, 5, 12, 18 or 28 percent");
  String invoiceNo=request.invoiceNumber.trim().toUpperCase(Locale.ROOT);
  if(invoices.existsByInvoiceNumberIgnoreCase(invoiceNo)) throw conflict("Invoice number already exists");
  BigDecimal alreadyBilled=invoices.findByDispatchIdOrderByCreatedAtDesc(dispatchId).stream()
   .map(x->x.quantity).reduce(BigDecimal.ZERO,BigDecimal::add);
  if(alreadyBilled.add(request.quantity).compareTo(dispatch.quantity)>0)
   throw conflict("Invoice quantity exceeds dispatched quantity");
  if(request.notes!=null && request.notes.trim().length()>500) throw bad("Notes cannot exceed 500 characters");
  BigDecimal taxable=request.quantity.multiply(request.unitPrice).setScale(2,RoundingMode.HALF_UP);
  BigDecimal tax=taxable.multiply(normalizedRate).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP);
  BigDecimal cgst=BigDecimal.ZERO,sgst=BigDecimal.ZERO,igst=BigDecimal.ZERO;
  if("INTRA_STATE".equals(request.taxType)){cgst=tax.divide(new BigDecimal("2"),2,RoundingMode.HALF_UP);sgst=tax.subtract(cgst);}
  else igst=tax;
  ErpInvoice invoice=new ErpInvoice();
  invoice.invoiceNumber=invoiceNo; invoice.dispatchId=dispatchId; invoice.productionOrderId=dispatch.productionOrderId;
  invoice.customerName=dispatch.customerName; invoice.productCode=dispatch.productCode; invoice.productName=dispatch.productName;
  invoice.quantity=request.quantity; invoice.unit=dispatch.unit; invoice.unitPrice=request.unitPrice;
  invoice.taxableAmount=taxable; invoice.taxType=request.taxType; invoice.gstRate=normalizedRate;
  invoice.cgstAmount=cgst; invoice.sgstAmount=sgst; invoice.igstAmount=igst;
  invoice.totalAmount=taxable.add(cgst).add(sgst).add(igst); invoice.paidAmount=BigDecimal.ZERO.setScale(2);
  invoice.paymentStatus="UNPAID"; invoice.invoiceDate=request.invoiceDate; invoice.notes=request.notes==null?"":request.notes.trim();
  return invoices.save(invoice);
 }

 @PostMapping("/invoices/{invoiceId}/payments")
 @Transactional
 public ErpInvoice recordPayment(@PathVariable Long invoiceId,@RequestBody PaymentRequest request){
  ErpInvoice invoice=invoices.findById(invoiceId).orElseThrow(()->missing("Invoice not found"));
  if(request.amount==null || request.amount.signum()<=0 || request.amount.scale()>2 || request.amount.precision()>14)
   throw bad("Payment amount must be positive with at most 2 decimal places");
  if(invoice.paidAmount.add(request.amount).compareTo(invoice.totalAmount)>0)
   throw conflict("Payment cannot exceed invoice outstanding amount");
  invoice.paidAmount=invoice.paidAmount.add(request.amount).setScale(2,RoundingMode.HALF_UP);
  invoice.paymentStatus=invoice.paidAmount.compareTo(invoice.totalAmount)==0?"PAID":"PARTIALLY_PAID";
  ErpInvoice saved=invoices.save(invoice);
  LocalDate date=request.paymentDate==null?LocalDate.now():request.paymentDate;
  if(date.isAfter(LocalDate.now()))throw bad("Payment date cannot be in the future");
  ErpCashTransaction tx=new ErpCashTransaction();tx.direction="IN";tx.sourceType="INVOICE";tx.sourceId=invoice.id;
  tx.counterparty=invoice.customerName;tx.description="Customer payment for "+invoice.invoiceNumber;
  tx.amount=request.amount.setScale(2,RoundingMode.HALF_UP);tx.paymentMethod=paymentMethod(request.paymentMethod);
  tx.transactionDate=date;tx.reference=trim(request.reference,80);cashTransactions.save(tx);
  return saved;
 }
 @GetMapping("/invoices") public List<ErpInvoice> all(){return invoices.findAll();}
 @GetMapping("/invoices/{invoiceId}") public ErpInvoice get(@PathVariable Long invoiceId){
  return invoices.findById(invoiceId).orElseThrow(()->missing("Invoice not found"));
 }
 public static class InvoiceRequest{
  public String invoiceNumber; public BigDecimal quantity; public BigDecimal unitPrice;
  public BigDecimal gstRate; public String taxType; public LocalDate invoiceDate; public String notes;
 }
 public static class PaymentRequest{public BigDecimal amount;public String paymentMethod;public LocalDate paymentDate;public String reference;}
 private String paymentMethod(String value){String m=value==null?"CASH":value.trim().toUpperCase(Locale.ROOT);if(!Set.of("CASH","BANK","UPI","CHEQUE","CARD").contains(m))throw bad("Payment method must be CASH, BANK, UPI, CHEQUE or CARD");return m;}
 private String trim(String value,int max){if(value==null||value.isBlank())return null;if(value.trim().length()>max)throw bad("Reference is too long");return value.trim();}
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
 private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}