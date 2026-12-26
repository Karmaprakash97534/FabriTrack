package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="erp_remnants", uniqueConstraints=@UniqueConstraint(columnNames="reference"))
public class ErpRemnant {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,length=80,unique=true) public String reference;
    @Column(nullable=false) public Long materialId;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal quantity;
    @Column(nullable=false,length=20) public String unit;
    @Column(length=100) public String location;
    @Column(length=80) public String sourceReference;
    @Column(length=300) public String notes;
    @Column(nullable=false,length=20) public String status="AVAILABLE";
    @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}
