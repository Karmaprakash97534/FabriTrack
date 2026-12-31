package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpSession;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class VendorEnquiryControllerTest {
 @Test void vendorEnquirySummaryDoesNotExposeFreeTextCustomerNotes(){
  SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);EnquiryRepository enquiries=mock(EnquiryRepository.class);EnquiryDocumentRepository documents=mock(EnquiryDocumentRepository.class);ObjectProvider<CustomerEnquiryDocumentController> signer=mock(ObjectProvider.class);
  Supplier vendor=new Supplier();vendor.id=17L;vendor.active=true;vendor.status="VERIFIED";vendor.accountPasswordHash="hash";when(suppliers.findById(17L)).thenReturn(Optional.of(vendor));
  HttpSession session=mock(HttpSession.class);when(session.getAttribute(VendorAuthController.SESSION_VENDOR_ID)).thenReturn(17L);
  EnquiryAssignment assignment=new EnquiryAssignment();assignment.id=3L;assignment.enquiryId=42L;assignment.supplierId=17L;assignment.status="ASSIGNED";
  when(assignments.findBySupplierIdAndStatusOrderByAssignedAtDesc(17L,"ASSIGNED")).thenReturn(List.of(assignment));
  Enquiry enquiry=new Enquiry();enquiry.id=42L;enquiry.workType="Steel fabrication";enquiry.notes="Call customer on private mobile 9999999999";
  when(enquiries.findById(42L)).thenReturn(Optional.of(enquiry));
  var result=new VendorEnquiryController(suppliers,assignments,enquiries,documents,signer).assignedEnquiries(session);
  assertEquals(1,result.size());assertEquals("Steel fabrication",result.get(0).get("workType"));assertFalse(result.get(0).containsKey("notes"));assertFalse(result.get(0).containsKey("phone"));assertFalse(result.get(0).containsKey("customerName"));
 }
 @Test void unassignedVendorCannotAccessEnquiryDrawings(){
  SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);EnquiryRepository enquiries=mock(EnquiryRepository.class);EnquiryDocumentRepository documents=mock(EnquiryDocumentRepository.class);ObjectProvider<CustomerEnquiryDocumentController> signer=mock(ObjectProvider.class);
  Supplier vendor=new Supplier();vendor.id=17L;vendor.active=true;vendor.status="VERIFIED";vendor.accountPasswordHash="hash";when(suppliers.findById(17L)).thenReturn(Optional.of(vendor));
  HttpSession session=mock(HttpSession.class);when(session.getAttribute(VendorAuthController.SESSION_VENDOR_ID)).thenReturn(17L);
  VendorEnquiryController controller=new VendorEnquiryController(suppliers,assignments,enquiries,documents,signer);
  var error=assertThrows(ResponseStatusException.class,()->controller.assignedDrawings(42L,session));
  assertEquals(404,error.getStatusCode().value());verifyNoInteractions(documents,signer);
 }
 @Test void revokedVendorCannotDownloadAssignedDrawing(){
  SupplierRepository suppliers=mock(SupplierRepository.class);EnquiryAssignmentRepository assignments=mock(EnquiryAssignmentRepository.class);EnquiryRepository enquiries=mock(EnquiryRepository.class);EnquiryDocumentRepository documents=mock(EnquiryDocumentRepository.class);ObjectProvider<CustomerEnquiryDocumentController> signer=mock(ObjectProvider.class);
  Supplier vendor=new Supplier();vendor.id=17L;vendor.active=true;vendor.status="VERIFIED";vendor.accountPasswordHash="hash";when(suppliers.findById(17L)).thenReturn(Optional.of(vendor));
  HttpSession session=mock(HttpSession.class);when(session.getAttribute(VendorAuthController.SESSION_VENDOR_ID)).thenReturn(17L);
  VendorEnquiryController controller=new VendorEnquiryController(suppliers,assignments,enquiries,documents,signer);
  var error=assertThrows(ResponseStatusException.class,()->controller.drawingDownload(42L,6L,session));
  assertEquals(404,error.getStatusCode().value());verifyNoInteractions(documents,signer);
 }
}