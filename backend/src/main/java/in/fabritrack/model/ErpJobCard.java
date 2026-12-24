package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name="erp_job_cards")
public class ErpJobCard {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long productionOrderId;
 @Column(nullable=false,length=60) public String stage;
 public Long assignedWorkerId;
 @Column(nullable=false,precision=12,scale=3) public BigDecimal plannedQuantity;
 @Column(nullable=false,precision=12,scale=3) public BigDecimal completedQuantity=BigDecimal.ZERO;
 @Column(nullable=false,length=30) public String status="OPEN";
 @Column(length=1000) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}