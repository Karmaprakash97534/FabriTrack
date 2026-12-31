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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VendorAuthControllerTest {
 private String hash(String token) {
  try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
  catch(Exception e) { throw new RuntimeException(e); }
 }
 private Supplier eligible(String token) {
  Supplier s=new Supplier();s.id=9L;s.companyName="Verified Fab";s.status="VERIFIED";s.active=true;
  s.inviteTokenHash=hash(token);s.inviteExpiresAt=LocalDateTime.now().plusHours(1);return s;
 }

 @Test void acceptsValidInviteOnlyAfterAtomicConsumptionAndCreatesSession() {
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
  String token="abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";Supplier s=eligible(token);
  when(repo.findByInviteTokenHash(hash(token))).thenReturn(Optional.of(s));
  when(encoder.encode("StrongPass123")).thenReturn("bcrypt-hash");
  when(repo.consumeInvite(eq(9L),eq(hash(token)),eq("bcrypt-hash"),any(LocalDateTime.class))).thenReturn(1);
  HttpSession session=mock(HttpSession.class);HttpServletRequest request=mock(HttpServletRequest.class);
  var result=new VendorAuthController(repo,encoder).acceptInvite(Map.of("token",token,"password","StrongPass123"),session,request);
  assertEquals(9L,result.get("id"));
  verify(repo).consumeInvite(eq(9L),eq(hash(token)),eq("bcrypt-hash"),any(LocalDateTime.class));
  verify(request).changeSessionId();verify(session).setAttribute(VendorAuthController.SESSION_VENDOR_ID,9L);
  verify(repo,never()).save(any());
 }

 @Test void rejectsConcurrentReplayWhenAtomicConsumeFindsTokenAlreadyUsed() {
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
  String token="abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";Supplier s=eligible(token);
  when(repo.findByInviteTokenHash(hash(token))).thenReturn(Optional.of(s));
  when(encoder.encode("StrongPass123")).thenReturn("bcrypt-hash");
  when(repo.consumeInvite(eq(9L),eq(hash(token)),eq("bcrypt-hash"),any(LocalDateTime.class))).thenReturn(0);
  HttpSession session=mock(HttpSession.class);HttpServletRequest request=mock(HttpServletRequest.class);
  var error=assertThrows(ResponseStatusException.class,()->new VendorAuthController(repo,encoder)
      .acceptInvite(Map.of("token",token,"password","StrongPass123"),session,request));
  assertEquals(400,error.getStatusCode().value());
  verify(session,never()).setAttribute(anyString(),any());
  verify(request,never()).changeSessionId();
 }

 @Test void rejectsExpiredInvitationBeforeAtomicConsumption() {
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
  String token="abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";Supplier s=eligible(token);
  s.inviteExpiresAt=LocalDateTime.now().minusMinutes(1);
  when(repo.findByInviteTokenHash(hash(token))).thenReturn(Optional.of(s));
  var error=assertThrows(ResponseStatusException.class,()->new VendorAuthController(repo,encoder)
      .acceptInvite(Map.of("token",token,"password","StrongPass123"),mock(HttpSession.class),mock(HttpServletRequest.class)));
  assertEquals(400,error.getStatusCode().value());verifyNoInteractions(encoder);
  verify(repo,never()).consumeInvite(any(),any(),any(),any());
 }

 @Test void loginRejectsUnverifiedVendor() {
  SupplierRepository repo=mock(SupplierRepository.class);PasswordEncoder encoder=mock(PasswordEncoder.class);
  Supplier s=new Supplier();s.id=5L;s.email="vendor@example.com";s.status="PENDING";s.active=false;s.accountPasswordHash="hash";
  when(repo.findByEmailIgnoreCase("vendor@example.com")).thenReturn(Optional.of(s));
  var error=assertThrows(ResponseStatusException.class,()->new VendorAuthController(repo,encoder)
      .login(Map.of("email","vendor@example.com","password","StrongPass123"),mock(HttpSession.class),mock(HttpServletRequest.class)));
  assertEquals(401,error.getStatusCode().value());verifyNoInteractions(encoder);
 }
}
