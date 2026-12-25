package in.fabritrack.controller;

import in.fabritrack.model.Project;
import in.fabritrack.model.ProjectUpdate;
import in.fabritrack.repo.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerProjectUpdateValidationTest {
 private ApiController controller(ProjectRepository projects, ProjectUpdateRepository updates) {
  return new ApiController(mock(EnquiryRepository.class), mock(WorkerRepository.class), projects,
   mock(QuotationRepository.class), mock(CustomerRepository.class), updates, mock(PaymentRepository.class));
 }

 @Test void rejectsNullBodyBeforeProjectLookup() {
  ProjectRepository projects=mock(ProjectRepository.class);
  ProjectUpdateRepository updates=mock(ProjectUpdateRepository.class);

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(projects,updates).addProjectUpdate(7L,null));

  assertEquals(400,error.getStatusCode().value());
  verify(projects,never()).findById(any());
  verify(projects,never()).save(any(Project.class));
  verify(updates,never()).save(any(ProjectUpdate.class));
 }

 @Test void rejectsBlankMessageBeforeProjectLookup() {
  ProjectRepository projects=mock(ProjectRepository.class);
  ProjectUpdateRepository updates=mock(ProjectUpdateRepository.class);

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(projects,updates).addProjectUpdate(7L,java.util.Map.of("message","  ")));

  assertEquals(400,error.getStatusCode().value());
  verify(projects,never()).findById(any());
 }

 @Test void rejectsUnknownStatusBeforeProjectLookup() {
  ProjectRepository projects=mock(ProjectRepository.class);
  ProjectUpdateRepository updates=mock(ProjectUpdateRepository.class);
  var body=java.util.Map.of("message","Work started","status","FINISHED");

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(projects,updates).addProjectUpdate(7L,body));

  assertEquals(400,error.getStatusCode().value());
  verify(projects,never()).findById(any());
 }

 @Test void rejectsInvalidDeliveryStatusBeforeProjectLookup() {
  ProjectRepository projects=mock(ProjectRepository.class);
  ProjectUpdateRepository updates=mock(ProjectUpdateRepository.class);
  var body=java.util.Map.of("message","Dispatch update","deliveryStatus","SHIPPED");

  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller(projects,updates).addProjectUpdate(7L,body));

  assertEquals(400,error.getStatusCode().value());
  verify(projects,never()).findById(any());
 }

 @Test void acceptsTrimmedMessageAndNormalizedStatuses() {
  ProjectRepository projects=mock(ProjectRepository.class);
  ProjectUpdateRepository updates=mock(ProjectUpdateRepository.class);
  Project project=new Project(); project.id=7L; project.status="PLANNING";
  when(projects.findById(7L)).thenReturn(Optional.of(project));
  when(projects.save(any(Project.class))).thenAnswer(call->call.getArgument(0));
  when(updates.save(any(ProjectUpdate.class))).thenAnswer(call->call.getArgument(0));
  var body=java.util.Map.of("message","  Work started  ","status","in_progress","deliveryStatus","in_production");

  ProjectUpdate saved=controller(projects,updates).addProjectUpdate(7L,body);

  assertEquals("Work started",saved.message);
  assertEquals("IN_PROGRESS",saved.status);
  assertEquals("IN_PROGRESS",project.status);
  assertEquals("IN_PRODUCTION",project.deliveryStatus);
  verify(projects).save(project);
  verify(updates).save(any(ProjectUpdate.class));
 }
}
