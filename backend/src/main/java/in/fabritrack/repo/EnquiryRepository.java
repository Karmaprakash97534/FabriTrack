package in.fabritrack.repo;
import in.fabritrack.model.Enquiry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface EnquiryRepository extends JpaRepository<Enquiry,Long> {
 List<Enquiry> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
