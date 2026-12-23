package in.fabritrack.repo;

import in.fabritrack.model.CustomerFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CustomerFeedbackRepository extends JpaRepository<CustomerFeedback, Long> {
    List<CustomerFeedback> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    boolean existsByCustomerIdAndProjectId(Long customerId, Long projectId);
}