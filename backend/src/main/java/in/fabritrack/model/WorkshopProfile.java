package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "workshop_profiles", indexes = {
    @Index(name = "idx_workshop_public_status", columnList = "verificationStatus,active"),
    @Index(name = "idx_workshop_city", columnList = "city")
})
public class WorkshopProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 160)
    public String businessName;

    @Column(nullable = false, length = 300)
    public String tradeCategories;

    @Column(nullable = false, length = 100)
    public String city;

    @Column(nullable = false, length = 100)
    public String state;

    @Column(length = 1000)
    public String description;

    @Column(length = 200)
    public String website;

    @Column(nullable = false, length = 20)
    public String verificationStatus = "PENDING";

    @Column(nullable = false)
    public boolean active = false;

    @Column(nullable = false)
    public LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    public LocalDateTime updatedAt = LocalDateTime.now();
}
