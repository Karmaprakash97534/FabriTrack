package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_cash_transactions", indexes={@Index(name="idx_erp_cash_date",columnList="transactionDate"),@Index(name="idx_erp_cash_source",columnList="sourceType,sourceId")})
public class ErpCashTransaction {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=8) public String direction;
 @Column(nullable=false,length=24) public String sourceType;
 @Column(nullable=false) public Long sourceId;
 @Column(nullable=false,length=140) public String counterparty;
 @Column(nullable=false,length=180) public String description;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal amount;
 @Column(nullable=false,length=16) public String paymentMethod;
 @Column(nullable=false) public LocalDate transactionDate;
 @Column(length=80) public String reference;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}