package in.fabritrack.controller;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpRemnant;
import in.fabritrack.model.ErpRemnantMovement;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpRemnantRepository;
import in.fabritrack.repo.ErpRemnantMovementRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpRemnantControllerTest {
    private ErpRemnantRepository remnants;
    private ErpMaterialRepository materials;
    private ErpRemnantController controller;
    private ErpRemnantMovementRepository movements;
    private ErpProductionOrderRepository orders;
    private ErpMaterial material;

    @BeforeEach void setUp(){
        remnants=mock(ErpRemnantRepository.class); materials=mock(ErpMaterialRepository.class);
        movements=mock(ErpRemnantMovementRepository.class); orders=mock(ErpProductionOrderRepository.class);
        controller=new ErpRemnantController(remnants,materials,movements,orders);
        material=new ErpMaterial();material.id=12L;material.sku="ALU-40";material.name="Aluminium section";
        material.unit="MM";material.businessUnit="ALUMINIUM";material.active=true;
        when(materials.findById(12L)).thenReturn(Optional.of(material));
        when(remnants.save(any(ErpRemnant.class))).thenAnswer(invocation->invocation.getArgument(0));
    }

    @Test void registersReusableRemnantWithoutCreatingStockMovement(){
        var request=new ErpRemnantController.RemnantRequest();request.materialId=12L;
        request.quantity=new BigDecimal("1250.000");request.unit="mm";request.location="Rack B";
        request.sourceReference="CUT-REF-7";
        ErpRemnant saved=controller.create(request);
        assertEquals(new BigDecimal("1250.000"),saved.quantity);
        assertEquals("MM",saved.unit);assertEquals("AVAILABLE",saved.status);
        assertEquals("Rack B",saved.location);
        verify(remnants).save(any(ErpRemnant.class));
    }

    @Test void rejectsUnitMismatch(){
        var request=new ErpRemnantController.RemnantRequest();request.materialId=12L;
        request.quantity=BigDecimal.ONE;request.unit="KG";
        assertThrows(ResponseStatusException.class,()->controller.create(request));
        verify(remnants,never()).save(any());
    }

    @Test void rejectsZeroQuantity(){
        var request=new ErpRemnantController.RemnantRequest();request.materialId=12L;
        request.quantity=BigDecimal.ZERO;request.unit="MM";
        assertThrows(ResponseStatusException.class,()->controller.create(request));
        verify(remnants,never()).save(any());
    }
    @Test void consumesRemnantAndUpdatesBalanceWithoutStockMovement() {
        ErpRemnant row=new ErpRemnant(); row.id=3L; row.materialId=12L; row.quantity=new BigDecimal("1250.000"); row.status="AVAILABLE";
        ErpProductionOrder order=new ErpProductionOrder(); order.id=22L; order.orderNumber="FT-22"; order.businessUnit="ALUMINIUM"; order.status="IN_PROGRESS";
        when(remnants.findByIdForUpdate(3L)).thenReturn(Optional.of(row));
        when(orders.findByIdForUpdate(22L)).thenReturn(Optional.of(order));
        when(remnants.save(any(ErpRemnant.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movements.save(any(ErpRemnantMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        var req=new ErpRemnantController.ConsumeRequest(); req.productionOrderId=22L; req.quantity=new BigDecimal("250.000");
        ErpRemnantMovement result=controller.consume(3L,req);
        assertEquals(new BigDecimal("1000.000"),row.quantity);
        assertEquals(new BigDecimal("250.000"),result.quantity);
        verify(movements).save(any(ErpRemnantMovement.class));
    }

    @Test void rejectsConsumptionAboveAvailableBalance() {
        ErpRemnant row=new ErpRemnant(); row.id=3L; row.materialId=12L; row.quantity=new BigDecimal("10.000"); row.status="AVAILABLE";
        ErpProductionOrder order=new ErpProductionOrder(); order.id=22L; order.orderNumber="FT-22"; order.businessUnit="ALUMINIUM"; order.status="IN_PROGRESS";
        when(remnants.findByIdForUpdate(3L)).thenReturn(Optional.of(row));
        when(orders.findByIdForUpdate(22L)).thenReturn(Optional.of(order));
        var req=new ErpRemnantController.ConsumeRequest(); req.productionOrderId=22L; req.quantity=new BigDecimal("11");
        assertThrows(ResponseStatusException.class,() -> controller.consume(3L,req));
        verify(movements,never()).save(any());
    }


    @Test void fullyConsumesRemnantAndMarksItConsumed() {
        ErpRemnant row=new ErpRemnant(); row.id=4L; row.materialId=12L; row.quantity=new BigDecimal("500.000"); row.status="AVAILABLE";
        ErpProductionOrder order=new ErpProductionOrder(); order.id=23L; order.orderNumber="FT-23"; order.businessUnit="ALUMINIUM"; order.status="PLANNED";
        when(remnants.findByIdForUpdate(4L)).thenReturn(Optional.of(row));
        when(orders.findByIdForUpdate(23L)).thenReturn(Optional.of(order));
        when(remnants.save(any(ErpRemnant.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movements.save(any(ErpRemnantMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        var req=new ErpRemnantController.ConsumeRequest(); req.productionOrderId=23L; req.quantity=new BigDecimal("500.000");
        ErpRemnantMovement result=controller.consume(4L,req);
        assertEquals(BigDecimal.ZERO.setScale(3),row.quantity);
        assertEquals("CONSUMED",row.status);
        assertEquals(BigDecimal.ZERO.setScale(3),result.balanceAfter);
        verify(movements).save(any(ErpRemnantMovement.class));
    }

    @Test void rejectsConsumptionForDifferentBusinessUnit() {
        ErpRemnant row=new ErpRemnant(); row.id=5L; row.materialId=12L; row.quantity=new BigDecimal("100.000"); row.status="AVAILABLE";
        ErpProductionOrder order=new ErpProductionOrder(); order.id=24L; order.orderNumber="FT-24"; order.businessUnit="FURNITURE"; order.status="IN_PROGRESS";
        when(remnants.findByIdForUpdate(5L)).thenReturn(Optional.of(row));
        when(orders.findByIdForUpdate(24L)).thenReturn(Optional.of(order));
        var req=new ErpRemnantController.ConsumeRequest(); req.productionOrderId=24L; req.quantity=new BigDecimal("10.000");
        assertThrows(ResponseStatusException.class,() -> controller.consume(5L,req));
        assertEquals(new BigDecimal("100.000"),row.quantity);
        verify(remnants,never()).save(any());
        verify(movements,never()).save(any());
    }
}
