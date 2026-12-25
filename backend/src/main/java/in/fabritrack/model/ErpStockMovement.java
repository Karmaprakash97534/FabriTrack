package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name="erp_stock_movements")
public class ErpStockMovement {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long materialId;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal quantityDelta;
 @Column(nullable=false,length=40) public String movementType;
 @Column(nullable=false,length=240) public String reason;
 @Column(length=80) public String reference;
 @Column(unique=true,length=36) public String idempotencyKey;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();

 public BigDecimal quantityDelta() { return quantityDelta; }
}
