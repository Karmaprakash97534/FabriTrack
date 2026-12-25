package in.fabritrack.controller;

import in.fabritrack.model.Worker;
import in.fabritrack.repo.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiControllerWorkerValidationTest {
    private ApiController controller(WorkerRepository workers) {
        return new ApiController(mock(EnquiryRepository.class), workers,
                mock(ProjectRepository.class), mock(QuotationRepository.class),
                mock(CustomerRepository.class), mock(ProjectUpdateRepository.class),
                mock(PaymentRepository.class));
    }

    private Worker validWorker() {
        Worker worker = new Worker();
        worker.fullName = "  Asha Sharma  ";
        worker.phone = " 9876543210 ";
        worker.trade = " Welder ";
        return worker;
    }

    @Test
    void rejectsNullWorkerBody() {
        WorkerRepository workers = mock(WorkerRepository.class);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(workers).addWorker(null));
        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(workers);
    }

    @Test
    void rejectsNegativeExperienceBeforeSaving() {
        WorkerRepository workers = mock(WorkerRepository.class);
        Worker input = validWorker();
        input.experienceYears = -1;

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(workers).addWorker(input));

        assertEquals(400, error.getStatusCode().value());
        verify(workers, never()).save(any(Worker.class));
    }

    @Test
    void rejectsWorkerTextThatExceedsAllowedLength() {
        WorkerRepository workers = mock(WorkerRepository.class);
        Worker input = validWorker();
        input.skillNotes = "x".repeat(501);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(workers).addWorker(input));

        assertEquals(400, error.getStatusCode().value());
        verify(workers, never()).save(any(Worker.class));
    }

    @Test
    void trimsTextAndAppliesSafeDefaultsWhenCreatingWorker() {
        WorkerRepository workers = mock(WorkerRepository.class);
        when(workers.save(any(Worker.class))).thenAnswer(call -> call.getArgument(0));
        Worker input = validWorker();

        Worker saved = controller(workers).addWorker(input);

        assertEquals("Asha Sharma", saved.fullName);
        assertEquals("9876543210", saved.phone);
        assertEquals("Welder", saved.trade);
        assertEquals(0, saved.experienceYears);
        assertEquals("PROJECT", saved.workMode);
        assertEquals("AVAILABLE", saved.availability);
    }

    @Test
    void rejectsInvalidAvailabilityOnUpdate() {
        WorkerRepository workers = mock(WorkerRepository.class);
        Worker input = validWorker();
        input.availability = "UNKNOWN";
        when(workers.findById(7L)).thenReturn(Optional.of(new Worker()));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(workers).updateWorker(7L, input));

        assertEquals(400, error.getStatusCode().value());
        verify(workers, never()).save(any(Worker.class));
    }

    @Test
    void validatesUpdateBeforeLookingUpExistingWorker() {
        WorkerRepository workers = mock(WorkerRepository.class);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller(workers).updateWorker(7L, null));

        assertEquals(400, error.getStatusCode().value());
        verify(workers, never()).findById(any());
    }
}
