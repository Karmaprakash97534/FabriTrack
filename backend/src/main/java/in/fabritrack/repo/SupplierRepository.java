package in.fabritrack.repo;

import in.fabritrack.model.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    boolean existsByGstinIgnoreCase(String gstin);
    Optional<Supplier> findByEmailIgnoreCase(String email);
    Optional<Supplier> findByInviteTokenHash(String inviteTokenHash);
}
