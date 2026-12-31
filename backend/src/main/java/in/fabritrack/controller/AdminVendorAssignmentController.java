package in.fabritrack.controller;
import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/enquiries/{enquiryId}/assignments")
public class AdminVendorAssignmentController {
 private final EnquiryRepository enquiries;private final SupplierRepository suppliers;private final EnquiryAssignmentRepository assignments;
 public AdminVendorAssignmentController(EnquiryRepository e,SupplierRepository s,EnquiryAssignmentRepository a){this.enquiries=e;this.suppliers=s;this.assignments=a;}
 public record AssignmentRequest(@NotNull Long supplierId){}
 public record InviteResponse(Long supplierId,String companyName,String invitationToken,LocalDateTime expiresAt){}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public EnquiryAssignment assign(@PathVariable Long enquiryId,@Valid @RequestBody AssignmentRequest body){
  if(!enquiries.existsById(enquiryId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
  Supplier s=suppliers.findById(body.supplierId()).filter(x->x.active&&"VERIFIED".equals(x.status)).orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Only verified active vendors can be assigned"));
  EnquiryAssignment a=assignments.findByEnquiryIdAndSupplierId(enquiryId,s.id).orElseGet(EnquiryAssignment::new);
  if("ASSIGNED".equals(a.status)&&a.id!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Vendor is already assigned");
  a.enquiryId=enquiryId;a.supplierId=s.id;a.status="ASSIGNED";a.assignedAt=LocalDateTime.now();a.revokedAt=null;return assignments.save(a);
 }
 @GetMapping public List<Map<String,Object>> list(@PathVariable Long enquiryId){
  if(!enquiries.existsById(enquiryId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
  return assignments.findByEnquiryIdOrderByAssignedAtDesc(enquiryId).stream().map(a->{Supplier s=suppliers.findById(a.supplierId).orElse(null);Map<String,Object> m=new LinkedHashMap<>();m.put("assignmentId",a.id);m.put("supplierId",a.supplierId);m.put("companyName",s==null?"Unavailable vendor":s.companyName);m.put("status",a.status);m.put("assignedAt",a.assignedAt);return m;}).toList();
 }
 @DeleteMapping("/{assignmentId}") @ResponseStatus(HttpStatus.NO_CONTENT) public void revoke(@PathVariable Long enquiryId,@PathVariable Long assignmentId){
  EnquiryAssignment a=assignments.findById(assignmentId).filter(x->x.enquiryId.equals(enquiryId)).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Assignment not found"));a.status="REVOKED";a.revokedAt=LocalDateTime.now();assignments.save(a);
 }
 @PostMapping("/vendor-invite/{supplierId}") public InviteResponse invite(@PathVariable Long enquiryId,@PathVariable Long supplierId){
  if(!enquiries.existsById(enquiryId))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Enquiry not found");
  if(assignments.findByEnquiryIdAndSupplierIdAndStatus(enquiryId,supplierId,"ASSIGNED").isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"Assign this vendor to the enquiry before issuing an invitation");
  Supplier s=suppliers.findById(supplierId).filter(x->x.active&&"VERIFIED".equals(x.status)&&x.email!=null&&!x.email.isBlank()).orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Verified vendor with email is required"));
  if(s.accountPasswordHash!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Vendor account is already activated; use the account recovery process");
  byte[] b=new byte[32];new java.security.SecureRandom().nextBytes(b);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(b);
  try{s.inviteTokenHash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(Exception ex){throw new IllegalStateException(ex);}
  s.inviteExpiresAt=LocalDateTime.now().plusHours(24);s.inviteUsedAt=null;suppliers.save(s);return new InviteResponse(s.id,s.companyName,token,s.inviteExpiresAt);
 }
}