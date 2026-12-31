package in.fabritrack.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity
@Table(name="enquiry_assignments",uniqueConstraints=@UniqueConstraint(name="uk_assignment_enquiry_supplier",columnNames={"enquiryId","supplierId"}),indexes={@Index(name="idx_assignment_supplier",columnList="supplierId"),@Index(name="idx_assignment_enquiry",columnList="enquiryId")})
public class EnquiryAssignment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long enquiryId;
 @Column(nullable=false) public Long supplierId;
 @Column(nullable=false,length=20) public String status="ASSIGNED";
 @Column(nullable=false) public LocalDateTime assignedAt=LocalDateTime.now();
 public LocalDateTime revokedAt;
}