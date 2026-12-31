package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(indexes = {
    @Index(name = "idx_quotation_customer_created", columnList = "customerId,createdAt"),
    @Index(name = "idx_quotation_enquiry", columnList = "enquiryId"),
    @Index(name = "idx_quotation_supplier", columnList = "supplierId")
})
public class Quotation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public Long customerId;
 public String customerName;
 public Long enquiryId;
 public Long supplierId;
 @Column(length=160) public String supplierName;
 @Column(length=500) public String workDescription;
 @Column(length=80) public String material;
 public Integer quantity;
 public BigDecimal unitRate;
 public BigDecimal totalAmount;
 public Integer leadTimeDays;
 public LocalDate validUntil;
 @Column(length=1200) public String terms;
 public String status = "DRAFT";
 public LocalDateTime createdAt = LocalDateTime.now();
}
