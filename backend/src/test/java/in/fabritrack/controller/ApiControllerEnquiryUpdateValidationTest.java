package in.fabritrack.controller;

import in.fabritrack.model.Enquiry;
import in.fabritrack.repo.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerEnquiryUpdateValidationTest {
 private ApiController controller(EnquiryRepository enquiries) {
  return new ApiController(enquiries,mock(WorkerRepository.class),mock(ProjectRepository.class),
   mock(QuotationRepository.class),mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),
   mock(PaymentRepository.class));
 }

 @Test void rejectsNullBodyBeforeLookingUpEnquiry() {
  EnquiryRepository enquiries=mock(EnquiryRepository.class);
  var error=assertThrows(ResponseStatusException.class,()->controller(enquiries).updateEnquiry(12L,null));
  assertEquals(400,error.getStatusCode().value());
  verify(enquiries,never()).findById(any());
  verify(enquiries,never()).save(any(Enquiry.class));
 }

 @Test void rejectsMissingRequiredFieldsBeforeLookingUpEnquiry() {
  EnquiryRepository enquiries=mock(EnquiryRepository.class);
  Enquiry input=new Enquiry(); input.customerName=" "; input.phone="9999999999"; input.workType="Gate";
  var error=assertThrows(ResponseStatusException.class,()->controller(enquiries).updateEnquiry(12L,input));
  assertEquals(400,error.getStatusCode().value());
  verify(enquiries,never()).findById(any());
 }

 @Test void rejectsOutOfRangeQuantityBeforeLookingUpEnquiry() {
  EnquiryRepository enquiries=mock(EnquiryRepository.class);
  Enquiry input=new Enquiry(); input.customerName="Customer"; input.phone="9999999999"; input.workType="Gate"; input.quantity=10001;
  var error=assertThrows(ResponseStatusException.class,()->controller(enquiries).updateEnquiry(12L,input));
  assertEquals(400,error.getStatusCode().value());
  verify(enquiries,never()).findById(any());
 }

 @Test void rejectsOverlongNotesBeforeLookingUpEnquiry() {
  EnquiryRepository enquiries=mock(EnquiryRepository.class);
  Enquiry input=new Enquiry(); input.customerName="Customer"; input.phone="9999999999"; input.workType="Gate"; input.notes="x".repeat(2001);
  var error=assertThrows(ResponseStatusException.class,()->controller(enquiries).updateEnquiry(12L,input));
  assertEquals(400,error.getStatusCode().value());
  verify(enquiries,never()).findById(any());
 }

 @Test void trimsFieldsAndDefaultsMissingQuantityWithoutChangingExistingStatus() {
  EnquiryRepository enquiries=mock(EnquiryRepository.class);
  Enquiry existing=new Enquiry(); existing.id=12L; existing.status="CONTACTED";
  when(enquiries.findById(12L)).thenReturn(Optional.of(existing));
  when(enquiries.save(any(Enquiry.class))).thenAnswer(invocation->invocation.getArgument(0));
  Enquiry input=new Enquiry(); input.customerName=" Customer "; input.phone=" 9999999999 ";
  input.workType=" Gate "; input.material=" MS "; input.dimensions=" "; input.quantity=null;
  input.location=" Workshop "; input.notes=" Details "; input.status=null;
  Enquiry saved=controller(enquiries).updateEnquiry(12L,input);
  assertEquals("Customer",saved.customerName);
  assertEquals("9999999999",saved.phone);
  assertEquals("Gate",saved.workType);
  assertEquals("MS",saved.material);
  assertNull(saved.dimensions);
  assertEquals(1,saved.quantity);
  assertEquals("Workshop",saved.location);
  assertEquals("Details",saved.notes);
  assertEquals("CONTACTED",saved.status);
  verify(enquiries).save(existing);
 }
}
