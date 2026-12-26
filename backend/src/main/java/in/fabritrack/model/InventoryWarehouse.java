package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
@Table(name="inventory_warehouses", uniqueConstraints=@UniqueConstraint(name="uk_inventory_warehouse_code",columnNames="code"))
public class InventoryWarehouse {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=30) public String code;
 @Column(nullable=false,length=120) public String name;
 @Column(length=180) public String location;
 @Column(nullable=false) public boolean active=true;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}