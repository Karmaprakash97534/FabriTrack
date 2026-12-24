package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "erp_bom_lines", indexes = {
    @Index(name = "idx_erp_bom_product", columnList = "productCode")
})
public class ErpBomLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 50)
    public String productCode;

    @Column(nullable = false, length = 140)
    public String productName;

    @Column(nullable = false, length = 40)
    public String businessUnit;

    @Column(nullable = false)
    public Long materialId;

    @Column(nullable = false, precision = 14, scale = 3)
    public BigDecimal quantityPerUnit;

    @Column(nullable = false, length = 20)
    public String unit;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}