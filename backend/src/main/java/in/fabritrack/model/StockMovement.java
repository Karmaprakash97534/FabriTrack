package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity
@Table(name="inventory_stock_movements",indexes={@Index(name="idx_stock_movement_material_warehouse",columnList="materialId,warehouseId"),@Index(name="idx_stock_movement_created",columnList="createdAt")})
public class StockMovement {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long materialId;
 @Column(nullable=false) public Long warehouseId;
 @Column(nullable=false,length=20) public String movementType;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal quantity;
 @Column(length=160) public String reference;
 @Column(length=500) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}