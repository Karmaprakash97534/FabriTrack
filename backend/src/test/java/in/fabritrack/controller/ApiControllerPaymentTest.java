package in.fabritrack.controller;

import in.fabritrack.model.Payment;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.*;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerPaymentTest {
 private ApiController controller(QuotationRepository quotations, PaymentRepository payments) {
  return new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),quotations,mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),payments);
 }

 private Payment input(Long quotationId, BigDecimal amount, String method) {
  Payment payment=new Payment(); payment.quotationId=quotationId; payment.amount=amount; payment.method=method;
  return payment;
 }

 @Test void rejectsPaymentLargerThanOutstandingBalance() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  Quotation quote=new Quotation(); quote.id=4L; quote.customerName="Customer"; quote.totalAmount=new BigDecimal("1000.00");
  Payment prior=new Payment(); prior.amount=new BigDecimal("700.00");
  when(quotations.findByIdForUpdate(4L)).thenReturn(Optional.of(quote));
  when(payments.findByQuotationId(4L)).thenReturn(java.util.List.of(prior));
  Payment input=input(4L,new BigDecimal("300.01"),"UPI");
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller(quotations,payments).recordPayment(input));
  assertEquals(409,error.getStatusCode().value());
  verify(payments,never()).save(any(Payment.class));
 }

 @Test void recordsPaymentWithinOutstandingBalance() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  Quotation quote=new Quotation(); quote.id=5L; quote.customerName="Customer"; quote.totalAmount=new BigDecimal("1000.00");
  when(quotations.findByIdForUpdate(5L)).thenReturn(Optional.of(quote));
  when(payments.findByQuotationId(5L)).thenReturn(java.util.List.of());
  when(payments.save(any(Payment.class))).thenAnswer(invocation->invocation.getArgument(0));
  Payment saved=controller(quotations,payments).recordPayment(input(5L,new BigDecimal("250.00"),"UPI"));
  assertEquals(new BigDecimal("250.00"),saved.amount);
  assertEquals("Customer",saved.customerName);
  verify(payments).save(any(Payment.class));
 }

 @Test void rejectsMissingQuotationIdBeforeDatabaseAccess() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(quotations,payments).recordPayment(input(null,new BigDecimal("10.00"),"UPI")));
  assertEquals(400,error.getStatusCode().value());
  verifyNoInteractions(quotations,payments);
 }

 @Test void rejectsNullZeroAndNegativeAmounts() {
  for (BigDecimal amount : new BigDecimal[] {null, BigDecimal.ZERO, new BigDecimal("-0.01")}) {
   QuotationRepository quotations=mock(QuotationRepository.class);
   PaymentRepository payments=mock(PaymentRepository.class);
   var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
    ()->controller(quotations,payments).recordPayment(input(8L,amount,"UPI")));
   assertEquals(400,error.getStatusCode().value());
   verifyNoInteractions(quotations,payments);
  }
 }

 @Test void rejectsAmountsWithMoreThanTwoDecimalPlacesOrExcessivePrecision() {
  for (BigDecimal amount : new BigDecimal[] {new BigDecimal("10.999"), new BigDecimal("12345678901.00")}) {
   QuotationRepository quotations=mock(QuotationRepository.class);
   PaymentRepository payments=mock(PaymentRepository.class);
   var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
    ()->controller(quotations,payments).recordPayment(input(8L,amount,"UPI")));
   assertEquals(400,error.getStatusCode().value());
   verifyNoInteractions(quotations,payments);
  }
 }

 @Test void rejectsBlankOrUnsupportedPaymentMethod() {
  for (String method : new String[] {null, "  ", "CRYPTO"}) {
   QuotationRepository quotations=mock(QuotationRepository.class);
   PaymentRepository payments=mock(PaymentRepository.class);
   var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
    ()->controller(quotations,payments).recordPayment(input(8L,new BigDecimal("10.00"),method)));
   assertEquals(400,error.getStatusCode().value());
   verifyNoInteractions(quotations,payments);
  }
 }

 @Test void rejectsOverlongPaymentReferenceBeforeDatabaseAccess() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  Payment payment=input(8L,new BigDecimal("10.00"),"UPI");
  payment.reference="R".repeat(101);
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(quotations,payments).recordPayment(payment));
  assertEquals(400,error.getStatusCode().value());
  verifyNoInteractions(quotations,payments);
 }

 @Test void returnsNotFoundWhenQuotationDoesNotExist() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  when(quotations.findByIdForUpdate(999L)).thenReturn(Optional.empty());
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(quotations,payments).recordPayment(input(999L,new BigDecimal("10.00"),"UPI")));
  assertEquals(404,error.getStatusCode().value());
  verifyNoInteractions(payments);
 }
}
