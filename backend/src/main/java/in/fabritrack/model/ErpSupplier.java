package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="erp_suppliers")
public class ErpSupplier {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=140) public String name;
 @Column(length=40) public String supplierType;
 @Column(length=25) public String phone;
 @Column(length=140) public String email;
 @Column(length=180) public String address;
 @Column(length=20) public String gstin;
 @Column(nullable=false) public boolean active=true;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}