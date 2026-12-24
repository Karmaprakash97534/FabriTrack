package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_purchase_orders", indexes=@Index(name="idx_erp_po_supplier", columnList="supplierId"))
public class ErpPurchaseOrder {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,unique=true,length=24) public String poNumber;
 @Column(nullable=false) public Long supplierId;
 @Column(nullable=false,length=20) public String status="DRAFT";
 public LocalDate expectedDate;
 @Column(length=500) public String notes;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal totalAmount=BigDecimal.ZERO;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal paidAmount=BigDecimal.ZERO;
 @Column(nullable=false,length=20) public String paymentStatus="UNPAID";
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}