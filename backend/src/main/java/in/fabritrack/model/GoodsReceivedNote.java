package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "goods_received_notes", uniqueConstraints = {
    @UniqueConstraint(name = "uk_grn_number", columnNames = "grnNumber")
}, indexes = {
    @Index(name = "idx_grn_purchase_order", columnList = "purchaseOrderId"),
    @Index(name = "idx_grn_status", columnList = "status")
})
public class GoodsReceivedNote {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, length = 40)
    public String grnNumber;
    @Column(nullable = false)
    public Long purchaseOrderId;
    @Column(nullable = false)
    public Long warehouseId;
    @Column(nullable = false, length = 20)
    public String status = "DRAFT";
    @Column(nullable = false)
    public LocalDate receivedDate = LocalDate.now();
    @Column(length = 500)
    public String notes;
    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();
    public LocalDateTime postedAt;
}
