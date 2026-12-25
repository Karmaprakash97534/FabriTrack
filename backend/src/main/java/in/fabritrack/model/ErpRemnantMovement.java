package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="erp_remnant_movements")
public class ErpRemnantMovement {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long remnantId;
    @Column(nullable=false) public Long productionOrderId;
    @Column(nullable=false,length=40) public String productionOrderNumber;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal quantity;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal balanceAfter;
    @Column(length=240) public String reason;
    @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}
