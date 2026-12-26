package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_production_orders")
public class ErpProductionOrder {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=40,unique=true) public String orderNumber;
 @Column(nullable=false,length=40) public String businessUnit;
 @Column(nullable=false,length=160) public String productName;
 @Column(length=50) public String productCode;
 @Column(nullable=false,length=140) public String customerName;
 @Column(nullable=false,precision=12,scale=3) public BigDecimal quantity;
 @Column(nullable=false,length=20) public String unit;
 @Column(nullable=false,length=30) public String status="PLANNED";
 public LocalDate targetDate;
 @Column(precision=14,scale=2) public BigDecimal estimatedCost=BigDecimal.ZERO;
 @Column(length=1200) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}