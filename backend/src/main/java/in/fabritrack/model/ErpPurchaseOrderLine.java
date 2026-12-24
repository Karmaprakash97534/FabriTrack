package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "erp_purchase_order_lines", indexes = @Index(name = "idx_erp_po_line_order", columnList = "purchaseOrderId"))
public class ErpPurchaseOrderLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public Long purchaseOrderId;
    @Column(nullable = false)
    public Long materialId;
    @Column(nullable = false, precision = 14, scale = 3)
    public BigDecimal orderedQuantity;
    @Column(nullable = false, precision = 14, scale = 3)
    public BigDecimal receivedQuantity = BigDecimal.ZERO;
    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal unitCost;
}