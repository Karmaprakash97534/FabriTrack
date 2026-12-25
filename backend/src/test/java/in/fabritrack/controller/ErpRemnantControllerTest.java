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

}
