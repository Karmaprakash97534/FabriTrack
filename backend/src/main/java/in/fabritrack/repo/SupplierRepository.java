package in.fabritrack.repo;

import in.fabritrack.model.Supplier;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    boolean existsByGstinIgnoreCase(String gstin);
    Optional<Supplier> findByEmailIgnoreCase(String email);
    Optional<Supplier> findByInviteTokenHash(String inviteTokenHash);

    @Modifying
    @Transactional
    @Query("""
        update Supplier s
           set s.accountPasswordHash = :passwordHash,
               s.inviteUsedAt = :usedAt,
               s.inviteTokenHash = null,
               s.inviteExpiresAt = null,
               s.accountActivatedAt = :usedAt
         where s.id = :supplierId
           and s.inviteTokenHash = :tokenHash
           and s.inviteUsedAt is null
           and s.inviteExpiresAt > :usedAt
           and s.active = true
           and s.status = 'VERIFIED'
        """)
    int consumeInvite(@Param("supplierId") Long supplierId,
                      @Param("tokenHash") String tokenHash,
                      @Param("passwordHash") String passwordHash,
                      @Param("usedAt") LocalDateTime usedAt);
}
