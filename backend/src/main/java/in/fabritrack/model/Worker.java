package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
public class Worker {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public String fullName;
 public String phone;
 public String trade;
 public Integer experienceYears;
 public String workMode = "PROJECT";
 public String availability = "AVAILABLE";
 public String skillNotes;
 public LocalDateTime createdAt = LocalDateTime.now();
}
