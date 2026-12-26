package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "purchase_orders", uniqueConstraints = {
    @UniqueConstraint(name = "uk_purchase_order_number", columnNames = "orderNumber")
}, indexes = {
    @Index(name = "idx_purchase_order_supplier", columnList = "supplierId"),
    @Index(name = "idx_purchase_order_status", columnList = "status")
})
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 40)
    public String orderNumber;

    @Column(nullable = false)
    public Long supplierId;

    @Column(nullable = false, length = 20)
    public String status = "DRAFT";

    @Column(nullable = false)
    public LocalDate orderDate = LocalDate.now();

    public LocalDate expectedDeliveryDate;

    @Column(nullable = false, precision = 14, scale = 2)
    public BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(length = 500)
    public String notes;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
}
