package in.fabritrack.controller;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpJobCardRepository;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import in.fabritrack.repo.ErpStockMovementRepository;
import in.fabritrack.repo.ErpSupplierRepository;
import in.fabritrack.repo.WorkerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ErpControllerTest {
    private ErpMaterialRepository materials;
    private ErpStockMovementRepository movements;
    private ErpSupplierRepository suppliers;
    private ErpProductionOrderRepository orders;
    private ErpJobCardRepository jobCards;
    private WorkerRepository workers;
    private ErpController controller;

    @BeforeEach
    void setUp() {
        materials = mock(ErpMaterialRepository.class);
        movements = mock(ErpStockMovementRepository.class);
        suppliers = mock(ErpSupplierRepository.class);
        orders = mock(ErpProductionOrderRepository.class);
        jobCards = mock(ErpJobCardRepository.class);
        workers = mock(WorkerRepository.class);
        controller = new ErpController(materials, movements, suppliers, orders, jobCards, workers);
    }

    @Test
    void createMaterialNormalizesSkuAndBusinessUnit() {
        ErpMaterial material = new ErpMaterial();
        material.sku = " ply-18mm ";
        material.name = "18mm plywood";
        material.businessUnit = "furniture";
        material.category = "BOARD";
        material.unit = "SHEET";
        when(materials.findBySkuIgnoreCase("ply-18mm")).thenReturn(Optional.empty());
        when(materials.save(any(ErpMaterial.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Map<String, Object> result = controller.createMaterial(material);

        assertEquals("PLY-18MM", result.get("sku"));
        assertEquals("FURNITURE", result.get("businessUnit"));
        assertEquals(BigDecimal.ZERO.setScale(3), result.get("currentStock"));
        verify(materials).save(material);
    }

    @Test
    void createMaterialRejectsDuplicateSku() {
        ErpMaterial material = new ErpMaterial();
        material.sku = "PLY-18MM";
        material.name = "18mm plywood";
        material.businessUnit = "FURNITURE";
        material.category = "BOARD";
        material.unit = "SHEET";
        when(materials.findBySkuIgnoreCase("PLY-18MM")).thenReturn(Optional.of(new ErpMaterial()));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.createMaterial(material));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(materials, never()).save(any());
    }

    @Test
    void stockIssueCannotMakeInventoryNegative() {
        ErpMaterial material = new ErpMaterial();
        material.id = 7L;
        material.openingStock = new BigDecimal("2.000");
        when(materials.findByIdForUpdate(7L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.recordMovement(7L, Map.of(
                        "quantity", "3",
                        "movementType", "ISSUE",
                        "reason", "Production consumption")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(movements, never()).save(any());
    }

    @Test
    void stockReceiptPersistsPositiveMovement() {
        ErpMaterial material = new ErpMaterial();
        material.id = 8L;
        material.openingStock = new BigDecimal("1.000");
        when(materials.findByIdForUpdate(8L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(8L)).thenReturn(List.of());

        controller.recordMovement(8L, Map.of(
                "quantity", "4.500",
                "movementType", "RECEIPT",
                "reason", "Supplier delivery",
                "reference", "GRN-001"));

        verify(movements).save(argThat(movement ->
                movement.materialId.equals(8L)
                        && movement.quantityDelta.compareTo(new BigDecimal("4.500")) == 0
                        && movement.movementType.equals("RECEIPT")));
    }

    @Test
    void productionOrderCanMoveFromPlannedToInProgress() {
        ErpProductionOrder order = new ErpProductionOrder();
        order.id = 15L;
        order.status = "PLANNED";
        when(orders.findByIdForUpdate(15L)).thenReturn(Optional.of(order));
        when(orders.save(any(ErpProductionOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ErpProductionOrder updated = controller.updateOrderStatus(15L, Map.of("status", "IN_PROGRESS"));

        assertEquals("IN_PROGRESS", updated.status);
        verify(orders).save(order);
    }

    @Test
    void productionOrderCannotBeCompletedDirectlyFromPlanned() {
        ErpProductionOrder order = new ErpProductionOrder();
        order.id = 16L;
        order.status = "PLANNED";
        when(orders.findByIdForUpdate(16L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateOrderStatus(16L, Map.of("status", "COMPLETED")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orders, never()).save(any());
    }

    @Test
    void completedProductionOrderCannotBeReopened() {
        ErpProductionOrder order = new ErpProductionOrder();
        order.id = 17L;
        order.status = "COMPLETED";
        when(orders.findByIdForUpdate(17L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateOrderStatus(17L, Map.of("status", "IN_PROGRESS")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orders, never()).save(any());
    }

    @Test
    void productionOrderCanBeCancelledOnlyBeforeWorkStarts() {
        ErpProductionOrder order = new ErpProductionOrder();
        order.id = 18L;
        order.status = "IN_PROGRESS";
        when(orders.findByIdForUpdate(18L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.updateOrderStatus(18L, Map.of("status", "CANCELLED")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orders, never()).save(any());
    }

}
