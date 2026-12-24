package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/erp/attendance")
public class ErpWorkerAttendanceController {
    private final WorkerRepository workers;
    private final ErpProductionOrderRepository orders;
    private final ErpWorkerAttendanceRepository attendance;
    public ErpWorkerAttendanceController(WorkerRepository workers, ErpProductionOrderRepository orders,
            ErpWorkerAttendanceRepository attendance) {
        this.workers=workers; this.orders=orders; this.attendance=attendance;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ErpWorkerAttendance mark(@RequestBody AttendanceRequest request) {
        if(request.workerId==null || request.attendanceDate==null || request.status==null
                || request.dailyWage==null)
            throw bad("Worker, date, attendance status and daily wage are required");
        Worker worker=workers.findById(request.workerId)
                .orElseThrow(()->missing("Worker not found"));
        if(request.attendanceDate.isAfter(LocalDate.now())) throw bad("Attendance date cannot be in the future");
        String status=request.status.trim().toUpperCase(Locale.ROOT);
        if(!Set.of("PRESENT","HALF_DAY","ABSENT").contains(status))
            throw bad("Status must be PRESENT, HALF_DAY or ABSENT");
        if(request.dailyWage.signum()<0 || request.dailyWage.scale()>2 || request.dailyWage.precision()>12)
            throw bad("Daily wage must be non-negative with at most 2 decimal places");
        if(attendance.existsByWorkerIdAndAttendanceDate(request.workerId,request.attendanceDate))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Attendance already exists for this worker and date");
        if(request.productionOrderId!=null && !orders.existsById(request.productionOrderId))
            throw missing("Production order not found");
        BigDecimal multiplier="PRESENT".equals(status)?BigDecimal.ONE:
                "HALF_DAY".equals(status)?new BigDecimal("0.5"):BigDecimal.ZERO;
        ErpWorkerAttendance record=new ErpWorkerAttendance();
        record.workerId=worker.id; record.productionOrderId=request.productionOrderId;
        record.attendanceDate=request.attendanceDate; record.status=status;
        record.dailyWage=request.dailyWage;
        record.earnedWage=request.dailyWage.multiply(multiplier).setScale(2,RoundingMode.HALF_UP);
        record.notes=request.notes==null?"":request.notes.trim();
        if(record.notes.length()>500) throw bad("Notes cannot exceed 500 characters");
        return attendance.save(record);
    }

    @GetMapping("/date/{date}")
    public List<ErpWorkerAttendance> byDate(@PathVariable LocalDate date) {
        return attendance.findByAttendanceDateOrderByWorkerIdAsc(date);
    }

    @GetMapping("/worker/{workerId}")
    public List<ErpWorkerAttendance> byWorker(@PathVariable Long workerId) {
        if(!workers.existsById(workerId)) throw missing("Worker not found");
        return attendance.findByWorkerIdOrderByAttendanceDateDesc(workerId);
    }

    @GetMapping("/payroll-summary")
    public Map<String,Object> payroll(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        if(from==null || to==null || from.isAfter(to)) throw bad("Valid from and to dates are required");
        List<ErpWorkerAttendance> rows=attendance.findAll().stream()
                .filter(x->!x.attendanceDate.isBefore(from)&&!x.attendanceDate.isAfter(to)).toList();
        BigDecimal wages=rows.stream().map(x->x.earnedWage).reduce(BigDecimal.ZERO,BigDecimal::add);
        long present=rows.stream().filter(x->"PRESENT".equals(x.status)).count();
        long halfDay=rows.stream().filter(x->"HALF_DAY".equals(x.status)).count();
        long absent=rows.stream().filter(x->"ABSENT".equals(x.status)).count();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("from",from); result.put("to",to); result.put("attendanceEntries",rows.size());
        result.put("presentEntries",present); result.put("halfDayEntries",halfDay);
        result.put("absentEntries",absent); result.put("totalEarnedWages",wages.setScale(2,RoundingMode.HALF_UP));
        return result;
    }

    public static class AttendanceRequest {
        public Long workerId;
        public Long productionOrderId;
        public LocalDate attendanceDate;
        public String status;
        public BigDecimal dailyWage;
        public String notes;
    }
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private ResponseStatusException missing(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
}