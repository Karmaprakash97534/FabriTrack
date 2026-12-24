package in.fabritrack.model;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Entity @Table(name="erp_invoices")
public class ErpInvoice {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=40,unique=true) public String invoiceNumber;
 @Column(nullable=false) public Long dispatchId;
 @Column(nullable=false) public Long productionOrderId;
 @Column(nullable=false,length=120) public String customerName;
 @Column(nullable=false,length=60) public String productCode;
 @Column(nullable=false,length=160) public String productName;
 @Column(nullable=false,precision=14,scale=3) public BigDecimal quantity;
 @Column(nullable=false,length=20) public String unit;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal unitPrice;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal taxableAmount;
 @Column(nullable=false,length=20) public String taxType;
 @Column(nullable=false,precision=5,scale=2) public BigDecimal gstRate;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal cgstAmount;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal sgstAmount;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal igstAmount;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal totalAmount;
 @Column(nullable=false,precision=14,scale=2) public BigDecimal paidAmount=BigDecimal.ZERO;
 @Column(nullable=false,length=24) public String paymentStatus="UNPAID";
 @Column(nullable=false) public LocalDate invoiceDate;
 @Column(length=500) public String notes;
 @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}