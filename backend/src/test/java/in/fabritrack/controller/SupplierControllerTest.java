package in.fabritrack.controller;

import in.fabritrack.model.Supplier;
import in.fabritrack.repo.SupplierRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SupplierControllerTest {
    @Test
    void publicRegistrationCreatesPendingInactiveSupplierAndReturnsSafeReceipt() {
        SupplierRepository repository = mock(SupplierRepository.class);
        when(repository.save(any(Supplier.class))).thenAnswer(call -> {
            Supplier supplier = call.getArgument(0);
            supplier.id = 41L;
            return supplier;
        });
        SupplierController controller = new SupplierController(repository);

        var receipt = controller.create(new SupplierController.SupplierRequest(
            "Acme Fabrication", "Asha", "+91 9876543210", null, null,
            "Hyderabad", "Steel structures, gates", "Workshop capacity details"
        ));

        assertEquals(41L, receipt.id());
        assertEquals("Acme Fabrication", receipt.companyName());
        assertEquals("PENDING", receipt.status());
        verify(repository).save(argThat(supplier ->
            "PENDING".equals(supplier.status) && !supplier.active
                && "Hyderabad".equals(supplier.address)
                && "Steel structures, gates".equals(supplier.specialities)
        ));
    }

    @Test
    void duplicateGstinIsRejectedBeforeSaving() {
        SupplierRepository repository = mock(SupplierRepository.class);
        when(repository.existsByGstinIgnoreCase("22ABCDE1234F1Z5")).thenReturn(true);
        SupplierController controller = new SupplierController(repository);

        var error = assertThrows(ResponseStatusException.class, () -> controller.create(
            new SupplierController.SupplierRequest(
                "Acme Fabrication", "Asha", "+91 9876543210", null, "22ABCDE1234F1Z5",
                "Hyderabad", "Steel structures", null
            )
        ));

        assertEquals(409, error.getStatusCode().value());
        verify(repository, never()).save(any(Supplier.class));
    }

    @Test
    void adminCanVerifySupplierAndOnlyVerifiedStatusActivatesIt() {
        SupplierRepository repository = mock(SupplierRepository.class);
        Supplier supplier = new Supplier();
        supplier.id = 7L;
        when(repository.findById(7L)).thenReturn(Optional.of(supplier));
        when(repository.save(any(Supplier.class))).thenAnswer(call -> call.getArgument(0));
        SupplierController controller = new SupplierController(repository);

        Supplier verified = controller.verify(7L, new SupplierController.VerificationRequest("verified"));
        assertEquals("VERIFIED", verified.status);
        assertTrue(verified.active);
        assertNotNull(verified.reviewedAt);

        Supplier rejected = controller.verify(7L, new SupplierController.VerificationRequest("rejected"));
        assertEquals("REJECTED", rejected.status);
        assertFalse(rejected.active);
    }

    @Test
    void unsupportedVerificationStatusIsRejected() {
        SupplierRepository repository = mock(SupplierRepository.class);
        SupplierController controller = new SupplierController(repository);

        var error = assertThrows(ResponseStatusException.class, () ->
            controller.verify(7L, new SupplierController.VerificationRequest("APPROVED"))
        );

        assertEquals(400, error.getStatusCode().value());
        verify(repository, never()).findById(any());
        verify(repository, never()).save(any(Supplier.class));
    }
}
