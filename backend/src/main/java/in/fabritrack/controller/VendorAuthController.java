package in.fabritrack.controller;
import in.fabritrack.model.Supplier;
import in.fabritrack.repo.SupplierRepository;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/vendor/auth")
public class VendorAuthController {
 public static final String SESSION_VENDOR_ID="FABRITRACK_VENDOR_ID";
 private final SupplierRepository suppliers; private final PasswordEncoder encoder;
 public VendorAuthController(SupplierRepository suppliers,PasswordEncoder encoder){this.suppliers=suppliers;this.encoder=encoder;}
 @PostMapping("/accept-invite")
 public Map<String,Object> acceptInvite(@RequestBody Map<String,String> body,HttpSession session,HttpServletRequest request){
  String raw=clean(body==null?null:body.get("token")); String password=body==null?null:body.get("password");
  if(raw.length()<32||raw.length()>100||password==null||password.length()<10||password.getBytes(StandardCharsets.UTF_8).length>72)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"A valid invitation and password of 10-72 UTF-8 bytes are required");
  String hash=sha256(raw);
  Supplier s=suppliers.findAll().stream().filter(x->x.inviteTokenHash!=null&&MessageDigest.isEqual(x.inviteTokenHash.getBytes(StandardCharsets.US_ASCII),hash.getBytes(StandardCharsets.US_ASCII))).findFirst()
   .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invitation is invalid or expired"));
  if(!s.active||!"VERIFIED".equals(s.status)||s.inviteUsedAt!=null||s.inviteExpiresAt==null||!s.inviteExpiresAt.isAfter(LocalDateTime.now()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invitation is invalid or expired");
  s.accountPasswordHash=encoder.encode(password);s.inviteUsedAt=LocalDateTime.now();s.inviteTokenHash=null;s.inviteExpiresAt=null;s.accountActivatedAt=LocalDateTime.now();suppliers.save(s);
  request.changeSessionId();session.setAttribute(SESSION_VENDOR_ID,s.id);return view(s);
 }
 @PostMapping("/login")
 public Map<String,Object> login(@RequestBody Map<String,String> body,HttpSession session,HttpServletRequest request){
  String email=clean(body==null?null:body.get("email"));String password=body==null?null:body.get("password");
  Supplier s=suppliers.findAll().stream().filter(x->x.email!=null&&x.email.equalsIgnoreCase(email)).findFirst().orElse(null);
  if(s==null||!s.active||!"VERIFIED".equals(s.status)||s.accountPasswordHash==null||password==null||password.getBytes(StandardCharsets.UTF_8).length>72||!encoder.matches(password,s.accountPasswordHash))
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password");
  request.changeSessionId();session.setAttribute(SESSION_VENDOR_ID,s.id);return view(s);
 }
 @GetMapping("/me") public Map<String,Object> me(HttpSession session){return view(currentVendor(session,suppliers));}
 @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT) public void logout(HttpSession session){session.invalidate();}
 static Supplier currentVendor(HttpSession session,SupplierRepository suppliers){
  Object id=session.getAttribute(SESSION_VENDOR_ID);if(!(id instanceof Long vendorId))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in to your vendor account");
  Supplier s=suppliers.findById(vendorId).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Vendor account unavailable"));
  if(!s.active||!"VERIFIED".equals(s.status)||s.accountPasswordHash==null)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Vendor account is not active");return s;
 }
 private Map<String,Object> view(Supplier s){return Map.of("id",s.id,"companyName",s.companyName,"contactName",s.contactName==null?"":s.contactName,"email",s.email==null?"":s.email,"status",s.status);}
 private static String clean(String s){return s==null?"":s.trim();}
 private static String sha256(String s){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
}