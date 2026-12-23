package in.fabritrack.controller;

import in.fabritrack.model.Worker;
import in.fabritrack.repo.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiControllerWorkerMatchingTest {
 @Test void ranksWorkersBySkillMatchAndAvailability() {
  WorkerRepository workers=mock(WorkerRepository.class);
  Worker available=new Worker(); available.id=1L; available.fullName="Asha"; available.trade="Welder";
  available.availability="AVAILABLE"; available.experienceYears=3; available.skillNotes="stainless steel welding";
  Worker busy=new Worker(); busy.id=2L; busy.fullName="Ravi"; busy.trade="Welder";
  busy.availability="BUSY"; busy.experienceYears=8; busy.skillNotes="stainless steel welding";
  when(workers.findAll()).thenReturn(List.of(busy,available));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),workers,mock(ProjectRepository.class),
   mock(QuotationRepository.class),mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  var result=controller.matchWorkers("stainless steel welding");
  assertEquals(2,result.size());
  assertEquals("Asha",result.get(0).get("fullName"));
  assertEquals(100,result.get(0).get("matchScore"));
  assertEquals("Ravi",result.get(1).get("fullName"));
 }
 @Test void excludesWorkersWithoutMatchingSkills() {
  WorkerRepository workers=mock(WorkerRepository.class);
  Worker painter=new Worker(); painter.id=3L; painter.fullName="Mohan"; painter.trade="Painter";
  painter.availability="AVAILABLE"; painter.skillNotes="spray paint";
  when(workers.findAll()).thenReturn(List.of(painter));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),workers,mock(ProjectRepository.class),
   mock(QuotationRepository.class),mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  assertTrue(controller.matchWorkers("CNC cutting").isEmpty());
 }
 @Test void rejectsBlankWorkType() {
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),mock(QuotationRepository.class),mock(CustomerRepository.class),
   mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller.matchWorkers(" "));
  assertEquals(400,error.getStatusCode().value());
 }
}
