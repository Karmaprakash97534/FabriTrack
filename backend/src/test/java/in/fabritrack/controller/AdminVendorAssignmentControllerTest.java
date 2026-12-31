package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
class AdminVendorAssignmentControllerTest {
 @Test void assignsOnlyVerifiedActiveVendor(){
  EnquiryRepository enquiries=mock(EnquiryRepository.class);SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);
  Supplier s=new Supplier();s.id=4L;s.active=true;s.status="VERIFIED";when(enquiries.existsById(10L)).thenReturn(true);when(suppliers.findById(4L)).thenReturn(Optional.of(s));when(assignments.findByEnquiryIdAndSupplierId(10L,4L)).thenReturn(Optional.empty());when(assignments.save(any())).thenAnswer(x->{EnquiryAssignment a=x.getArgument(0);a.id=22L;return a;});
  var a=new AdminVendorAssignmentController(enquiries,suppliers,assignments).assign(10L,new AdminVendorAssignmentController.AssignmentRequest(4L));
  assertEquals(22L,a.id);assertEquals("ASSIGNED",a.status);verify(assignments).save(any());
 }
 @Test void refusesUnverifiedVendor(){
  EnquiryRepository enquiries=mock(EnquiryRepository.class);SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);Supplier s=new Supplier();s.id=4L;s.status="PENDING";s.active=false;when(enquiries.existsById(10L)).thenReturn(true);when(suppliers.findById(4L)).thenReturn(Optional.of(s));
  var error=assertThrows(ResponseStatusException.class,()->new AdminVendorAssignmentController(enquiries,suppliers,assignments).assign(10L,new AdminVendorAssignmentController.AssignmentRequest(4L)));
  assertEquals(409,error.getStatusCode().value());verify(assignments,never()).save(any());
 }
 @Test void reactivatesRevokedAssignmentInsteadOfCreatingDuplicate(){
  EnquiryRepository enquiries=mock(EnquiryRepository.class);SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);Supplier s=new Supplier();s.id=4L;s.status="VERIFIED";s.active=true;EnquiryAssignment old=new EnquiryAssignment();old.id=8L;old.enquiryId=10L;old.supplierId=4L;old.status="REVOKED";when(enquiries.existsById(10L)).thenReturn(true);when(suppliers.findById(4L)).thenReturn(Optional.of(s));when(assignments.findByEnquiryIdAndSupplierId(10L,4L)).thenReturn(Optional.of(old));when(assignments.save(any())).thenAnswer(x->x.getArgument(0));
  var result=new AdminVendorAssignmentController(enquiries,suppliers,assignments).assign(10L,new AdminVendorAssignmentController.AssignmentRequest(4L));
  assertEquals(8L,result.id);assertEquals("ASSIGNED",result.status);assertNull(result.revokedAt);verify(assignments).save(old);
 }
}