package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpWorkerAttendanceControllerTest {
    private WorkerRepository workers;
    private ErpProductionOrderRepository orders;
    private ErpWorkerAttendanceRepository attendance;
    private ErpWorkerAttendanceController controller;

    @BeforeEach void setUp() {
        workers=mock(WorkerRepository.class); orders=mock(ErpProductionOrderRepository.class);
        attendance=mock(ErpWorkerAttendanceRepository.class);
        controller=new ErpWorkerAttendanceController(workers,orders,attendance);
    }

    @Test void calculatesFullDayWageAndSavesAttendance() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        when(attendance.existsByWorkerIdAndAttendanceDate(eq(3L),any())).thenReturn(false);
        when(attendance.save(any(ErpWorkerAttendance.class))).thenAnswer(invocation->invocation.getArgument(0));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="PRESENT"; request.dailyWage=new BigDecimal("850.00");
        var result=controller.mark(request);
        assertEquals(new BigDecimal("850.00"),result.earnedWage);
        verify(attendance).save(any(ErpWorkerAttendance.class));
    }

    @Test void calculatesHalfDayWage() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        when(attendance.existsByWorkerIdAndAttendanceDate(eq(3L),any())).thenReturn(false);
        when(attendance.save(any(ErpWorkerAttendance.class))).thenAnswer(invocation->invocation.getArgument(0));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="HALF_DAY"; request.dailyWage=new BigDecimal("850.00");
        var result=controller.mark(request);
        assertEquals(new BigDecimal("425.00"),result.earnedWage);
    }

    @Test void rejectsDuplicateAttendance() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        when(attendance.existsByWorkerIdAndAttendanceDate(eq(3L),any())).thenReturn(true);
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="PRESENT"; request.dailyWage=new BigDecimal("850.00");
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }

    @Test void rejectsFutureAttendanceDate() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now().plusDays(1);
        request.status="PRESENT"; request.dailyWage=new BigDecimal("850.00");
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }

    @Test void payrollSummaryLoadsOnlyRequestedDateRangeAndTotalsWages() {
        LocalDate from=LocalDate.of(2026,12,1), to=LocalDate.of(2026,12,31);
        ErpWorkerAttendance full=new ErpWorkerAttendance();
        full.attendanceDate=LocalDate.of(2026,12,2); full.status="PRESENT";
        full.earnedWage=new BigDecimal("850.00");
        ErpWorkerAttendance half=new ErpWorkerAttendance();
        half.attendanceDate=LocalDate.of(2026,12,3); half.status="HALF_DAY";
        half.earnedWage=new BigDecimal("425.00");
        when(attendance.findByAttendanceDateBetweenOrderByAttendanceDateAscWorkerIdAsc(from,to))
                .thenReturn(List.of(full,half));

        var result=controller.payroll(from,to);

        assertEquals(2,result.get("attendanceEntries"));
        assertEquals(1L,result.get("presentEntries"));
        assertEquals(1L,result.get("halfDayEntries"));
        assertEquals(new BigDecimal("1275.00"),result.get("totalEarnedWages"));
        verify(attendance).findByAttendanceDateBetweenOrderByAttendanceDateAscWorkerIdAsc(from,to);
        verify(attendance,never()).findAll();
    }
    @Test void rejectsUnsupportedAttendanceStatus() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="HOLIDAY"; request.dailyWage=new BigDecimal("850.00");
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }

    @Test void rejectsNegativeDailyWage() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="PRESENT"; request.dailyWage=new BigDecimal("-1.00");
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }

    @Test void rejectsDailyWageWithMoreThanTwoDecimalPlaces() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="PRESENT"; request.dailyWage=new BigDecimal("850.001");
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }

    @Test void rejectsAttendanceNotesLongerThan500Characters() {
        Worker worker=new Worker(); worker.id=3L;
        when(workers.findById(3L)).thenReturn(Optional.of(worker));
        when(attendance.existsByWorkerIdAndAttendanceDate(eq(3L),any())).thenReturn(false);
        var request=new ErpWorkerAttendanceController.AttendanceRequest();
        request.workerId=3L; request.attendanceDate=LocalDate.now();
        request.status="PRESENT"; request.dailyWage=new BigDecimal("850.00");
        request.notes="x".repeat(501);
        assertThrows(ResponseStatusException.class,()->controller.mark(request));
        verify(attendance,never()).save(any());
    }
}
