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
 @Test void rejectsPaymentLargerThanOutstandingBalance() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  Quotation quote=new Quotation(); quote.id=4L; quote.customerName="Customer"; quote.totalAmount=new BigDecimal("1000.00");
  Payment prior=new Payment(); prior.amount=new BigDecimal("700.00");
  when(quotations.findById(4L)).thenReturn(Optional.of(quote));
  when(payments.findByQuotationId(4L)).thenReturn(java.util.List.of(prior));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),quotations,mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),payments);
  Payment input=new Payment(); input.quotationId=4L; input.amount=new BigDecimal("300.01"); input.method="UPI";
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.recordPayment(input));
  assertEquals(409,error.getStatusCode().value());
  verify(payments,never()).save(any(Payment.class));
 }
 @Test void recordsPaymentWithinOutstandingBalance() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  Quotation quote=new Quotation(); quote.id=5L; quote.customerName="Customer"; quote.totalAmount=new BigDecimal("1000.00");
  when(quotations.findById(5L)).thenReturn(Optional.of(quote));
  when(payments.findByQuotationId(5L)).thenReturn(java.util.List.of());
  when(payments.save(any(Payment.class))).thenAnswer(invocation->invocation.getArgument(0));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),quotations,mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),payments);
  Payment input=new Payment(); input.quotationId=5L; input.amount=new BigDecimal("250.00"); input.method="UPI";
  Payment saved=controller.recordPayment(input);
  assertEquals(new BigDecimal("250.00"),saved.amount);
  assertEquals("Customer",saved.customerName);
  verify(payments).save(any(Payment.class));
 }

 @Test void rejectsNullPaymentBodyBeforeRepositoryLookup() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),quotations,mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),payments);

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller.recordPayment(null));

  assertEquals(400,error.getStatusCode().value());
  verify(quotations,never()).findById(any());
  verify(payments,never()).findByQuotationId(any());
  verify(payments,never()).save(any(Payment.class));
 }
 @Test void rejectsInvalidPaymentFieldsBeforeQuotationLookup() {
  QuotationRepository quotations=mock(QuotationRepository.class);
  PaymentRepository payments=mock(PaymentRepository.class);
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),quotations,mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),payments);
  Payment input=new Payment(); input.quotationId=9L; input.amount=new BigDecimal("0.00"); input.method="UPI";

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller.recordPayment(input));

  assertEquals(400,error.getStatusCode().value());
  verify(quotations,never()).findById(any());
  verify(payments,never()).save(any(Payment.class));
 }
}
