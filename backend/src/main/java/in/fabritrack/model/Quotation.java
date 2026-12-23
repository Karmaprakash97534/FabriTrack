package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@Entity
public class Quotation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public Long customerId;
 public String customerName;
 public String workDescription;
 public String material;
 public Integer quantity;
 public BigDecimal unitRate;
 public BigDecimal totalAmount;
 public String status = "DRAFT";
 public LocalDateTime createdAt = LocalDateTime.now();
}
