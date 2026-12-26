package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "purchase_order_lines", indexes = {
    @Index(name = "idx_po_lines_order", columnList = "purchaseOrderId"),
    @Index(name = "idx_po_lines_material", columnList = "materialId")
})
public class PurchaseOrderLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long purchaseOrderId;

    @Column(nullable = false)
    public Long materialId;

    @Column(nullable = false, precision = 14, scale = 3)
    public BigDecimal quantity;

    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal unitPrice;

    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal lineTotal;

    @Column(nullable = false, precision = 14, scale = 3, columnDefinition = "numeric(14,3) default 0")
    public BigDecimal receivedQuantity = BigDecimal.ZERO;
}
