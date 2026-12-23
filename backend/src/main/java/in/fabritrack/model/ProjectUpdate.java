package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class ProjectUpdate {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long projectId;
    public String status;
    @Column(length=1200) public String message;
    @Column(length=1000) public String photoUrl;
    public LocalDateTime createdAt = LocalDateTime.now();
}