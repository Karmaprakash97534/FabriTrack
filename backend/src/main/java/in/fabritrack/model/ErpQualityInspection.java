package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="erp_quality_inspections")
public class ErpQualityInspection {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long productionOrderId;
    @Column(nullable=false,length=80,unique=true) public String inspectionNumber;
    @Column(nullable=false) public LocalDate inspectionDate;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal inspectedQuantity;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal acceptedQuantity;
    @Column(nullable=false,precision=14,scale=3) public BigDecimal rejectedQuantity;
    @Column(nullable=false,length=20) public String outcome;
    @Column(length=1200) public String defectNotes;
    @Column(length=1200) public String correctiveAction;
    @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}