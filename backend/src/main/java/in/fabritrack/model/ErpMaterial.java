package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name="erp_materials", uniqueConstraints=@UniqueConstraint(columnNames="sku"))
public class ErpMaterial {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=40) public String sku;
 @Column(nullable=false,length=140) public String name;
 @Column(nullable=false,length=40) public String businessUnit;
 @Column(nullable=false,length=40) public String category;
 @Column(nullable=false,length=20) public String unit;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal openingStock=BigDecimal.ZERO;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal reorderLevel=BigDecimal.ZERO;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal unitCost=BigDecimal.ZERO;
 @Column(nullable=false) public boolean active=true;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}