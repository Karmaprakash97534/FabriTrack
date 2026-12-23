package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class CustomerFeedback {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long customerId;
    public Long projectId;
    public Integer rating;
    @Column(length=1500) public String comments;
    public LocalDateTime createdAt = LocalDateTime.now();
}