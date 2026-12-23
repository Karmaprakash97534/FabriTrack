package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
public class Enquiry {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public Long customerId;
 public String customerName;
 public String phone;
 public String workType;
 public String material;
 public String dimensions;
 public Integer quantity;
 public String location;
 public Boolean installationRequired;
 @Column(length=2000) public String notes;
 public String status = "NEW";
 public LocalDateTime createdAt = LocalDateTime.now();
}
