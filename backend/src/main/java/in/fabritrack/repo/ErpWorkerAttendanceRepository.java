package in.fabritrack.repo;

import in.fabritrack.model.ErpWorkerAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ErpWorkerAttendanceRepository extends JpaRepository<ErpWorkerAttendance,Long> {
    List<ErpWorkerAttendance> findByAttendanceDateOrderByWorkerIdAsc(LocalDate attendanceDate);
    List<ErpWorkerAttendance> findByWorkerIdOrderByAttendanceDateDesc(Long workerId);
    List<ErpWorkerAttendance> findByAttendanceDateBetweenOrderByAttendanceDateAscWorkerIdAsc(
            LocalDate from, LocalDate to);
    boolean existsByWorkerIdAndAttendanceDate(Long workerId, LocalDate attendanceDate);
}