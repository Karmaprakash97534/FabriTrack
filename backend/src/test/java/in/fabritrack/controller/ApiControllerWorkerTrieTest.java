package in.fabritrack.controller;

import in.fabritrack.model.Worker;
import in.fabritrack.repo.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiControllerWorkerTrieTest {
 @Test void suggestsSkillTokensInLexicalOrder() {
  Worker welder=new Worker(); welder.trade="Welder"; welder.skillNotes="Welding stainless steel";
  Worker fabricator=new Worker(); fabricator.trade="Fabricator"; fabricator.skillNotes="Welding and fitting";
  WorkerRepository workers=mock(WorkerRepository.class);
  when(workers.findAll()).thenReturn(List.of(welder,fabricator));
  ApiController controller=new ApiController(mock(EnquiryRepository.class),workers,mock(ProjectRepository.class),
   mock(QuotationRepository.class),mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  assertEquals(List.of("welder","welding"),controller.suggestWorkerSkills("wel"));
 }
 @Test void returnsEmptyForShortOrUnknownPrefix() {
  WorkerRepository workers=mock(WorkerRepository.class);
  when(workers.findAll()).thenReturn(List.of());
  ApiController controller=new ApiController(mock(EnquiryRepository.class),workers,mock(ProjectRepository.class),
   mock(QuotationRepository.class),mock(CustomerRepository.class),mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  assertTrue(controller.suggestWorkerSkills("w").isEmpty());
  assertTrue(controller.suggestWorkerSkills("xyz").isEmpty());
 }
 @Test void rejectsExcessivelyLongPrefix() {
  ApiController controller=new ApiController(mock(EnquiryRepository.class),mock(WorkerRepository.class),
   mock(ProjectRepository.class),mock(QuotationRepository.class),mock(CustomerRepository.class),
   mock(ProjectUpdateRepository.class),mock(PaymentRepository.class));
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,
   ()->controller.suggestWorkerSkills("a".repeat(41)));
  assertEquals(400,error.getStatusCode().value());
 }
}
