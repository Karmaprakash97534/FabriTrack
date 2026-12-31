package in.fabritrack.repo;

import in.fabritrack.model.SalesLead;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesLeadRepository extends JpaRepository<SalesLead, Long> {
}
