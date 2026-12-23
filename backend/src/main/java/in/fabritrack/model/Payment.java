package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity
public class Payment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Long quotationId;
 @Column(nullable=false,length=120) public String customerName;
 @Column(nullable=false,precision=12,scale=2) public BigDecimal amount;
 @Column(nullable=false,length=24) public String method;
 @Column(length=100) public String reference;
 @Column(nullable=false) public LocalDateTime paidAt=LocalDateTime.now();
}
