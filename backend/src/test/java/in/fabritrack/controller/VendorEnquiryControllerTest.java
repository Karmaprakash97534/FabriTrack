package in.fabritrack.controller;
import in.fabritrack.model.Supplier;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class VendorEnquiryControllerTest {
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