package in.fabritrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "customer_password_reset_tokens", indexes = @Index(name = "idx_password_reset_token_hash", columnList = "tokenHash", unique = true))
public class PasswordResetToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public Long customerId;
    @Column(nullable = false, unique = true, length = 64)
    public String tokenHash;
    @Column(nullable = false)
    public LocalDateTime expiresAt;
    public LocalDateTime usedAt;
    public LocalDateTime createdAt = LocalDateTime.now();
}