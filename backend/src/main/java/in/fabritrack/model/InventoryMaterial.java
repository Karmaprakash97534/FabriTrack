package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@Entity
@Table(name="inventory_materials", uniqueConstraints=@UniqueConstraint(name="uk_inventory_material_sku",columnNames="sku"))
public class InventoryMaterial {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=40) public String sku;
 @Column(nullable=false,length=160) public String name;
 @Column(nullable=false,length=30) public String unit;
 @Column(length=80) public String category;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal reorderLevel=BigDecimal.ZERO;
 @Column(nullable=false) public boolean active=true;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}