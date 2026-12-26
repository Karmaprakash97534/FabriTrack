package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "goods_received_note_lines", indexes = {
    @Index(name = "idx_grn_lines_grn", columnList = "goodsReceivedNoteId"),
    @Index(name = "idx_grn_lines_po_line", columnList = "purchaseOrderLineId")
})
public class GoodsReceivedNoteLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public Long goodsReceivedNoteId;
    @Column(nullable = false)
    public Long purchaseOrderLineId;
    @Column(nullable = false, precision = 14, scale = 3)
    public BigDecimal receivedQuantity;
}
