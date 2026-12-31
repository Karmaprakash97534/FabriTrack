package in.fabritrack.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "suppliers", indexes = {
    @Index(name = "idx_suppliers_name", columnList = "companyName"),
    @Index(name = "idx_suppliers_gstin", columnList = "gstin"),
    @Index(name = "idx_suppliers_status", columnList = "status")
})
public class Supplier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 160) public String companyName;
    @Column(length = 120) public String contactName;
    @Column(length = 20) public String phone;
    @Column(length = 160) public String email;
    @Column(length = 15) public String gstin;
    @Column(length = 300) public String address;
    @Column(length = 300) public String specialities;
    @Column(length = 1000) public String workshopDetails;
    @Column(nullable = false, length = 20) public String status = "PENDING";
    @Column(nullable = false) public boolean active = false;
    @Column(nullable = false) public LocalDateTime createdAt = LocalDateTime.now();
    public LocalDateTime reviewedAt;
    @JsonIgnore @Column(length = 100) public String accountPasswordHash;
    @JsonIgnore @Column(length = 64, unique = true) public String inviteTokenHash;
    @JsonIgnore public LocalDateTime inviteExpiresAt;
    @JsonIgnore public LocalDateTime inviteUsedAt;
    public LocalDateTime accountActivatedAt;
}