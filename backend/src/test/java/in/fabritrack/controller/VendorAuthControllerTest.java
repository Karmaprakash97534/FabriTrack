package in.fabritrack.controller;
import in.fabritrack.model.Supplier;
import in.fabritrack.repo.SupplierRepository;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
class VendorAuthControllerTest {
 @Test void acceptsOnlyValidSingleUseInviteAndCreatesSession(){
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
  String token="abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";String hash;
  try{hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new RuntimeException(e);}
  Supplier s=new Supplier();s.id=9L;s.companyName="Verified Fab";s.status="VERIFIED";s.active=true;s.inviteTokenHash=hash;s.inviteExpiresAt=LocalDateTime.now().plusHours(1);
  when(repo.findByInviteTokenHash(hash)).thenReturn(Optional.of(s));when(encoder.encode("StrongPass123")).thenReturn("bcrypt-hash");when(repo.save(any())).thenAnswer(x->x.getArgument(0));
  HttpSession session=mock(HttpSession.class);HttpServletRequest request=mock(HttpServletRequest.class);
  var result=new VendorAuthController(repo,encoder).acceptInvite(Map.of("token",token,"password","StrongPass123"),session,request);
  assertEquals(9L,result.get("id"));assertEquals("bcrypt-hash",s.accountPasswordHash);assertNull(s.inviteTokenHash);assertNotNull(s.inviteUsedAt);
  verify(request).changeSessionId();verify(session).setAttribute(VendorAuthController.SESSION_VENDOR_ID,9L);
 }
 @Test void rejectsExpiredInvitation(){
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);String token="abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";String hash;
  try{hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new RuntimeException(e);}
  Supplier s=new Supplier();s.id=3L;s.active=true;s.status="VERIFIED";s.inviteTokenHash=hash;s.inviteExpiresAt=LocalDateTime.now().minusMinutes(1);when(repo.findByInviteTokenHash(hash)).thenReturn(Optional.of(s));
  var error=assertThrows(ResponseStatusException.class,()->new VendorAuthController(repo,encoder).acceptInvite(Map.of("token",token,"password","StrongPass123"),mock(HttpSession.class),mock(HttpServletRequest.class)));
  assertEquals(400,error.getStatusCode().value());verify(repo,never()).save(any());
 }
 @Test void loginRejectsUnverifiedVendor(){
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);Supplier s=new Supplier();s.id=5L;s.email="vendor@example.com";s.status="PENDING";s.active=false;s.accountPasswordHash="hash";when(repo.findByEmailIgnoreCase("vendor@example.com")).thenReturn(Optional.of(s));
  var error=assertThrows(ResponseStatusException.class,()->new VendorAuthController(repo,encoder).login(Map.of("email","vendor@example.com","password","StrongPass123"),mock(HttpSession.class),mock(HttpServletRequest.class)));
  assertEquals(401,error.getStatusCode().value());verifyNoInteractions(encoder);
 }
}