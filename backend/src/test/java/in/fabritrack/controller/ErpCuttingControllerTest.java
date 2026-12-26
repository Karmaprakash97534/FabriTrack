package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpCuttingControllerTest {
    private ErpProductionOrderRepository orders;
    private ErpBomLineRepository bom;
    private ErpMaterialRepository materials;
    private ErpStockMovementRepository movements;
    private ErpCuttingRecordRepository records;
    private ErpCuttingController controller;

    @BeforeEach void setUp() {
        orders=mock(ErpProductionOrderRepository.class); bom=mock(ErpBomLineRepository.class);
        materials=mock(ErpMaterialRepository.class); movements=mock(ErpStockMovementRepository.class);
        records=mock(ErpCuttingRecordRepository.class);
        controller=new ErpCuttingController(orders,bom,materials,movements,records);
    }

    @Test void savesCuttingWastageAndStockIssue() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=5L; order.orderNumber="FT-87654321";
        order.productName="Steel Gate"; order.quantity=new BigDecimal("2"); order.status="IN_PROGRESS";
        ErpBomLine line=new ErpBomLine(); line.productName="Steel Gate"; line.materialId=8L;
        line.quantityPerUnit=new BigDecimal("5.000"); line.unit="KG";
        ErpMaterial material=new ErpMaterial(); material.id=8L; material.active=true;
        material.openingStock=new BigDecimal("30.000");
        when(orders.findById(5L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("GATE-01")).thenReturn(List.of(line));
        when(materials.findById(8L)).thenReturn(Optional.of(material));
        when(records.findByProductionOrderIdOrderByCreatedAtDesc(5L)).thenReturn(List.of());
        when(movements.findByMaterialIdOrderByCreatedAtDesc(8L)).thenReturn(List.of());
        var request=new ErpCuttingController.CuttingRequest();
        request.productCode="GATE-01"; request.materialId=8L;
        request.inputQuantity=new BigDecimal("4.000"); request.usableQuantity=new BigDecimal("3.500");
        var result=controller.create(5L,request);
        assertEquals(new BigDecimal("0.500"),result.wastageQuantity);
        assertEquals(new BigDecimal("3.500"),result.usableQuantity);
        verify(records).save(any(ErpCuttingRecord.class));
        verify(movements).save(argThat(m->m.quantityDelta.compareTo(new BigDecimal("-4.000"))==0
                && "CUTTING_ISSUE".equals(m.movementType)));
    }

    @Test void rejectsCuttingBeyondBomRequirement() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=5L; order.orderNumber="FT-87654321";
        order.productName="Steel Gate"; order.quantity=BigDecimal.ONE; order.status="PLANNED";
        ErpBomLine line=new ErpBomLine(); line.productName="Steel Gate"; line.materialId=8L;
        line.quantityPerUnit=new BigDecimal("5.000");
        ErpCuttingRecord previous=new ErpCuttingRecord(); previous.materialId=8L;
        previous.inputQuantity=new BigDecimal("4.000");
        when(orders.findById(5L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("GATE-01")).thenReturn(List.of(line));
        when(materials.findById(8L)).thenReturn(Optional.of(new ErpMaterial()));
        when(records.findByProductionOrderIdOrderByCreatedAtDesc(5L)).thenReturn(List.of(previous));
        var request=new ErpCuttingController.CuttingRequest();
        request.productCode="GATE-01"; request.materialId=8L;
        request.inputQuantity=new BigDecimal("2.000"); request.usableQuantity=BigDecimal.ONE;
        assertThrows(ResponseStatusException.class,()->controller.create(5L,request));
        verify(records,never()).save(any());
        verify(movements,never()).save(any());
    }
}