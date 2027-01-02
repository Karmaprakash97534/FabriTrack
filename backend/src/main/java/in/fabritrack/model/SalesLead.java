package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "sales_leads", indexes = {
    @Index(name = "idx_sales_leads_status", columnList = "status"),
    @Index(name = "idx_sales_leads_follow_up", columnList = "next_follow_up_date")
})
public class SalesLead {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 160)
    public String companyName;

    @Column(nullable = false, length = 120)
    public String contactName;

    @Column(nullable = false, length = 180)
    public String businessEmail;

    @Column(length = 25)
    public String phone;

    @Column(length = 100)
    public String city;

    @Column(length = 100)
    public String industry;

    @Column(length = 40)
    public String source = "OTHER";

    @Column(length = 120)
    public String owner;

    @Column(nullable = false, length = 30)
    public String status = "NEW";

    @Column(name = "next_follow_up_date")
    public LocalDate nextFollowUpDate;

    @Column(length = 1000)
    public String notes;

    @Column(length = 500)
    public String lostReason;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    public LocalDateTime updatedAt = LocalDateTime.now();
}
