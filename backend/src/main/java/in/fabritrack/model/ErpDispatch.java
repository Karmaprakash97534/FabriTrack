package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_dispatches")
public class ErpDispatch {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long productionOrderId;
 @Column(nullable=false,length=60) public String productCode;
 @Column(nullable=false,length=160) public String productName;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal quantity;
 @Column(nullable=false,length=20) public String unit;
 @Column(nullable=false,length=120) public String customerName;
 @Column(length=120) public String transporter;
 @Column(length=100) public String trackingNumber;
 @Column(nullable=false) public LocalDate dispatchDate;
 @Column(nullable=false,length=24) public String status="DISPATCHED";
 @Column(nullable=false,length=100,unique=true) public String reference;
 @Column(length=500) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}