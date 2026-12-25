package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDate;
@Entity
public class Project {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(unique = true)
 public Long quotationId;
 public Long customerId;
 public String projectName;
 public String customerName;
 public String workType;
 public String location;
 public String status = "PLANNING";
 public String deliveryStatus = "NOT_SCHEDULED";
 public LocalDate targetDate;
 public Long assignedWorkerId;
 @Column(length=2000) public String notes;
}
