package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.repo.*;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiControllerProjectPriorityQueueTest {
 @Test void returnsProjectsByNearestDeadlineAndExcludesCompletedProjects() {
  Project overdue=new Project(); overdue.id=1L; overdue.projectName="Overdue railing";
  overdue.status="IN_PROGRESS"; overdue.targetDate=LocalDate.now().minusDays(2);
  Project soon=new Project(); soon.id=2L; soon.projectName="Urgent gate";
  soon.status="PLANNING"; soon.targetDate=LocalDate.now().plusDays(3);
  Project later=new Project(); later.id=3L; later.projectName="Warehouse shed";
  later.status="IN_PROGRESS"; later.targetDate=LocalDate.now().plusDays(20);
  Project completed=new Project(); completed.id=4L; completed.projectName="Finished stairs";
  completed.status="COMPLETED"; completed.targetDate=LocalDate.now().minusDays(1);
  Project unscheduled=new Project(); unscheduled.id=5L; unscheduled.projectName="New canopy";
  unscheduled.status="PLANNING"; unscheduled.targetDate=null;

  ProjectRepository projects=mock(ProjectRepository.class);
  when(projects.findAll()).thenReturn(List.of(later,completed,unscheduled,soon,overdue));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   projects,mock(QuotationRepository.class),mock(CustomerRepository.class),
   mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));

  var result=controller.projectPriorityQueue();
  assertEquals(4,result.size());
  assertEquals("Overdue railing",result.get(0).get("projectName"));
  assertEquals("OVERDUE",result.get(0).get("priority"));
  assertEquals("Urgent gate",result.get(1).get("projectName"));
  assertEquals("DUE_SOON",result.get(1).get("priority"));
  assertEquals("Warehouse shed",result.get(2).get("projectName"));
  assertEquals("UPCOMING",result.get(2).get("priority"));
  assertEquals("New canopy",result.get(3).get("projectName"));
  assertEquals("UNSCHEDULED",result.get(3).get("priority"));
  assertFalse(result.stream().anyMatch(row->"Finished stairs".equals(row.get("projectName"))));
 }
}
