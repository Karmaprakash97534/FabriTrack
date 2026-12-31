package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.servlet.http.HttpSession;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/vendor")
public class VendorEnquiryController {
 private final SupplierRepository suppliers;private final EnquiryAssignmentRepository assignments;private final EnquiryRepository enquiries;private final EnquiryDocumentRepository documents;private final ObjectProvider<CustomerEnquiryDocumentController> signer;
 public VendorEnquiryController(SupplierRepository s,EnquiryAssignmentRepository a,EnquiryRepository e,EnquiryDocumentRepository d,ObjectProvider<CustomerEnquiryDocumentController> signer){this.suppliers=s;this.assignments=a;this.enquiries=e;this.documents=d;this.signer=signer;}
 @GetMapping("/enquiries") public List<Map<String,Object>> assignedEnquiries(HttpSession session){
  Supplier vendor=VendorAuthController.currentVendor(session,suppliers);
  return assignments.findBySupplierIdAndStatusOrderByAssignedAtDesc(vendor.id,"ASSIGNED").stream().map(a->enquiries.findById(a.enquiryId).map(e->{Map<String,Object> m=new LinkedHashMap<>();m.put("enquiryId",e.id);m.put("workType",e.workType);m.put("material",e.material);m.put("dimensions",e.dimensions);m.put("quantity",e.quantity);m.put("location",e.location);m.put("notes",e.notes);m.put("assignedAt",a.assignedAt);return m;}).orElse(null)).filter(Objects::nonNull).toList();
 }
 @GetMapping("/enquiries/{enquiryId}/documents") public List<Map<String,Object>> assignedDrawings(@PathVariable Long enquiryId,HttpSession session){
  Supplier v=VendorAuthController.currentVendor(session,suppliers);requireAssigned(enquiryId,v.id);
  return documents.findByEnquiryIdAndVerifiedTrueOrderByCreatedAtDesc(enquiryId).stream().map(d->Map.<String,Object>of("documentId",d.id,"fileName",d.originalFileName,"contentType",d.contentType,"sizeBytes",d.expectedSizeBytes)).toList();
 }
 @PostMapping("/enquiries/{enquiryId}/documents/{documentId}/download-url") public Map<String,Object> drawingDownload(@PathVariable Long enquiryId,@PathVariable Long documentId,HttpSession session){
  Supplier v=VendorAuthController.currentVendor(session,suppliers);requireAssigned(enquiryId,v.id);
  CustomerEnquiryDocumentController service=signer.getIfAvailable();if(service==null)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private drawing storage is not enabled");
  EnquiryDocument d=documents.findByIdAndEnquiryId(documentId,enquiryId).filter(x->x.verified).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Drawing not found"));return service.signedDownload(d);
 }
 private void requireAssigned(Long e,Long s){assignments.findByEnquiryIdAndSupplierIdAndStatus(e,s,"ASSIGNED").orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Assigned enquiry not found"));}
}