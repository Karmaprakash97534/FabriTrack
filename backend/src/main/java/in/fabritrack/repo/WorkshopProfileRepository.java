package in.fabritrack.repo;

import in.fabritrack.model.WorkshopProfile;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkshopProfileRepository extends JpaRepository<WorkshopProfile, Long> {
    List<WorkshopProfile> findByVerificationStatusAndActiveTrueOrderByBusinessNameAsc(String verificationStatus);
}
