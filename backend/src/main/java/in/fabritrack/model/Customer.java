package in.fabritrack.model;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@Entity
@Table(name = "customers", uniqueConstraints = @UniqueConstraint(columnNames = "email"))
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false, length = 120)
    public String fullName;
    @Column(nullable = false, unique = true, length = 180)
    public String email;
    @Column(nullable = false, length = 25)
    public String phone;
    @JsonIgnore
    @Column(nullable = false, length = 100)
    public String passwordHash;
    @Column(unique = true, length = 255)
    public String googleSubject;
    public LocalDateTime createdAt = LocalDateTime.now();
}
