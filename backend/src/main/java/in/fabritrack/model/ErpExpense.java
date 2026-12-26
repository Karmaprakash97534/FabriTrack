package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_expenses")
public class ErpExpense {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=24) public String category;
 @Column(nullable=false,length=180) public String description;
 @Column(length=140) public String payeeName;
 @Column(length=60) public String reference;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal amount;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal paidAmount=BigDecimal.ZERO;
 @Column(nullable=false,length=20) public String paymentStatus="UNPAID";
 @Column(nullable=false) public LocalDate expenseDate;
 @Column(length=500) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}