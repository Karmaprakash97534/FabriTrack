package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="erp_cutting_records", uniqueConstraints=@UniqueConstraint(columnNames="reference"))
public class ErpCuttingRecord {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long productionOrderId;
    @Column(nullable=false) public Long materialId;
    @Column(nullable=false,length=80,unique=true) public String reference;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal inputQuantity;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal usableQuantity;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal wastageQuantity;
    @Column(nullable=false,length=20) public String unit;
    @Column(length=500) public String notes;
    @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}