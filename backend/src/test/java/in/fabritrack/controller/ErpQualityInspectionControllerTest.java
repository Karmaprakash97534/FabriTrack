package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpQualityInspectionControllerTest {
    private ErpProductionOrderRepository orders;
    private ErpQualityInspectionRepository inspections;
    private ErpQualityInspectionController controller;

    @BeforeEach void setUp() {
        orders=mock(ErpProductionOrderRepository.class);
        inspections=mock(ErpQualityInspectionRepository.class);
        controller=new ErpQualityInspectionController(orders,inspections);
    }

    @Test void savesPassingInspection() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=2L; order.orderNumber="FT-2026-01";
        order.quantity=new BigDecimal("100.000");
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        when(inspections.findByProductionOrderIdOrderByInspectionDateDesc(2L)).thenReturn(List.of());
        when(inspections.save(any(ErpQualityInspection.class))).thenAnswer(invocation->invocation.getArgument(0));
        var request=new ErpQualityInspectionController.InspectionRequest();
        request.inspectionDate=LocalDate.now(); request.inspectedQuantity=new BigDecimal("20.000");
        request.acceptedQuantity=new BigDecimal("20.000"); request.rejectedQuantity=BigDecimal.ZERO;
        var result=controller.create(2L,request);
        assertEquals("PASS",result.outcome);
        verify(inspections).save(any(ErpQualityInspection.class));
    }

    @Test void marksMixedAcceptedAndRejectedAsRework() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=2L; order.orderNumber="FT-2026-01";
        order.quantity=new BigDecimal("100.000");
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        when(inspections.findByProductionOrderIdOrderByInspectionDateDesc(2L)).thenReturn(List.of());
        when(inspections.save(any(ErpQualityInspection.class))).thenAnswer(invocation->invocation.getArgument(0));
        var request=new ErpQualityInspectionController.InspectionRequest();
        request.inspectionDate=LocalDate.now(); request.inspectedQuantity=new BigDecimal("10.000");
        request.acceptedQuantity=new BigDecimal("8.000"); request.rejectedQuantity=new BigDecimal("2.000");
        assertEquals("REWORK",controller.create(2L,request).outcome);
    }

    @Test void rejectsQuantityMismatch() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=2L; order.quantity=new BigDecimal("100.000");
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        var request=new ErpQualityInspectionController.InspectionRequest();
        request.inspectionDate=LocalDate.now(); request.inspectedQuantity=new BigDecimal("10.000");
        request.acceptedQuantity=new BigDecimal("8.000"); request.rejectedQuantity=BigDecimal.ONE;
        assertThrows(ResponseStatusException.class,()->controller.create(2L,request));
        verify(inspections,never()).save(any());
    }

    @Test void preventsInspectingMoreThanOrderQuantity() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=2L; order.quantity=new BigDecimal("10.000");
        ErpQualityInspection prior=new ErpQualityInspection(); prior.inspectedQuantity=new BigDecimal("8.000");
        when(orders.findById(2L)).thenReturn(Optional.of(order));
        when(inspections.findByProductionOrderIdOrderByInspectionDateDesc(2L)).thenReturn(List.of(prior));
        var request=new ErpQualityInspectionController.InspectionRequest();
        request.inspectionDate=LocalDate.now(); request.inspectedQuantity=new BigDecimal("3.000");
        request.acceptedQuantity=new BigDecimal("3.000"); request.rejectedQuantity=BigDecimal.ZERO;
        assertThrows(ResponseStatusException.class,()->controller.create(2L,request));
        verify(inspections,never()).save(any());
    }
}