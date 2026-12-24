package in.fabritrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="erp_worker_attendance", uniqueConstraints=@UniqueConstraint(
        name="uk_erp_attendance_worker_date", columnNames={"workerId","attendanceDate"}))
public class ErpWorkerAttendance {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long workerId;
    public Long productionOrderId;
    @Column(nullable=false) public LocalDate attendanceDate;
    @Column(nullable=false,length=20) public String status;
    @Column(nullable=false,precision=12,scale=2) public BigDecimal dailyWage;
    @Column(nullable=false,precision=12,scale=2) public BigDecimal earnedWage;
    @Column(length=500) public String notes;
    @Column(nullable=false) public LocalDateTime createdAt=LocalDateTime.now();
}