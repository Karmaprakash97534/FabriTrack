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

class ErpProductionConsumptionControllerTest {
    private ErpProductionOrderRepository orders;
    private ErpBomLineRepository bom;
    private ErpMaterialRepository materials;
    private ErpStockMovementRepository movements;
    private ErpProductionConsumptionController controller;

    @BeforeEach void setUp() {
        orders=mock(ErpProductionOrderRepository.class); bom=mock(ErpBomLineRepository.class);
        materials=mock(ErpMaterialRepository.class); movements=mock(ErpStockMovementRepository.class);
        controller=new ErpProductionConsumptionController(orders,bom,materials,movements);
    }

    @Test void issuesMaterialAndRecordsNegativeStockMovement() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=4L; order.orderNumber="FT-12345678";
        order.productName="Dining Table"; order.quantity=new BigDecimal("2"); order.status="IN_PROGRESS";
        ErpBomLine line=new ErpBomLine(); line.productName="Dining Table"; line.materialId=9L;
        line.quantityPerUnit=new BigDecimal("3.000"); line.unit="PCS";
        ErpBomLine duplicateLine=new ErpBomLine(); duplicateLine.productName="Dining Table"; duplicateLine.materialId=9L;
        duplicateLine.quantityPerUnit=new BigDecimal("1.000"); duplicateLine.unit="PCS";
        ErpMaterial material=new ErpMaterial(); material.id=9L; material.sku="WOOD-01";
        material.name="Wood"; material.unit="PCS"; material.active=true; material.openingStock=new BigDecimal("10.000");
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(line,duplicateLine));
        when(materials.findByIdForUpdate(9L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(9L)).thenReturn(List.of());
        when(movements.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());

        var request=new ErpProductionConsumptionController.IssueRequest();
        request.requestId="req-001"; request.productCode="TABLE-01"; request.materialId=9L; request.quantity=new BigDecimal("2.000");
        var result=controller.issue(4L,request);

        assertEquals(new BigDecimal("8.000"),result.get("stockAfterIssue"));
        assertEquals(new BigDecimal("6.000"),result.get("remainingBomQuantity"));
        verify(movements).save(argThat(m->m.quantityDelta.compareTo(new BigDecimal("-2.000"))==0
                && "PRODUCTION_ISSUE".equals(m.movementType) && "PROD:FT-12345678:9".equals(m.reference)));
    }

    @Test void preventsMaterialIssueWhenAvailableStockIsInsufficient() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=4L; order.orderNumber="FT-12345678";
        order.productName="Dining Table"; order.quantity=new BigDecimal("1"); order.status="IN_PROGRESS";
        ErpBomLine line=new ErpBomLine(); line.productName="Dining Table"; line.materialId=9L;
        line.quantityPerUnit=new BigDecimal("5.000"); line.unit="PCS";
        ErpMaterial material=new ErpMaterial(); material.id=9L; material.unit="PCS"; material.active=true;
        material.openingStock=new BigDecimal("2.000");
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(line));
        when(materials.findByIdForUpdate(9L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(9L)).thenReturn(List.of());

        var request=new ErpProductionConsumptionController.IssueRequest();
        request.productCode="TABLE-01"; request.materialId=9L; request.quantity=new BigDecimal("3.000");

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.issue(4L,request));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT,error.getStatusCode());
        verify(movements,never()).save(any());
    }

    @Test void preventsIssuingMoreThanBomRequirement() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=4L; order.orderNumber="FT-12345678";
        order.productName="Dining Table"; order.quantity=new BigDecimal("1"); order.status="PLANNED";
        ErpBomLine line=new ErpBomLine(); line.productName="Dining Table"; line.materialId=9L;
        line.quantityPerUnit=new BigDecimal("3.000");
        ErpMaterial material=new ErpMaterial(); material.id=9L; material.unit="PCS"; material.active=true;
        material.openingStock=new BigDecimal("20.000");
        ErpStockMovement previous=new ErpStockMovement(); previous.movementType="PRODUCTION_ISSUE";
        previous.reference="PROD:FT-12345678:9"; previous.quantityDelta=new BigDecimal("-2.000");
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(line));
        when(materials.findByIdForUpdate(9L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(9L)).thenReturn(List.of(previous));
        var request=new ErpProductionConsumptionController.IssueRequest();
        request.productCode="TABLE-01"; request.materialId=9L; request.quantity=new BigDecimal("2.000");
        assertThrows(ResponseStatusException.class,()->controller.issue(4L,request));
        verify(movements,never()).save(any());
    }
    @Test void rejectsAnOverlongIdempotencyRequestId() {
        var request=new ErpProductionConsumptionController.IssueRequest();
        request.requestId="x".repeat(101); request.productCode="TABLE-01";
        request.materialId=9L; request.quantity=new BigDecimal("1.000");
        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.issue(4L,request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST,error.getStatusCode());
        verify(bom,never()).findByProductCodeIgnoreCaseOrderByIdAsc(anyString());
    }

    @Test void rejectsReusingAnIdempotencyKeyForDifferentQuantity() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=4L; order.orderNumber="FT-12345678";
        order.productName="Dining Table"; order.quantity=new BigDecimal("2"); order.status="IN_PROGRESS";
        ErpBomLine line=new ErpBomLine(); line.productName="Dining Table"; line.materialId=9L;
        line.quantityPerUnit=new BigDecimal("3.000"); line.unit="PCS";
        ErpMaterial material=new ErpMaterial(); material.id=9L; material.sku="WOOD-01";
        material.unit="PCS"; material.active=true;
        ErpStockMovement previous=new ErpStockMovement(); previous.id=77L; previous.materialId=9L;
        previous.reference="PROD:FT-12345678:9"; previous.movementType="PRODUCTION_ISSUE";
        previous.quantityDelta=new BigDecimal("-1.000");
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(line));
        when(materials.findByIdForUpdate(9L)).thenReturn(Optional.of(material));
        when(movements.findByIdempotencyKey(anyString())).thenReturn(Optional.of(previous));
        var request=new ErpProductionConsumptionController.IssueRequest(); request.requestId="retry-01";
        request.productCode="TABLE-01"; request.materialId=9L; request.quantity=new BigDecimal("2.000");
        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.issue(4L,request));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT,error.getStatusCode());
        verify(movements,never()).save(any());
    }

    @Test void replaysSameMaterialIssueRequestWithoutCreatingAnotherMovement() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=4L; order.orderNumber="FT-12345678";
        order.productName="Dining Table"; order.quantity=new BigDecimal("2"); order.status="IN_PROGRESS";
        ErpBomLine line=new ErpBomLine(); line.productName="Dining Table"; line.materialId=9L;
        line.quantityPerUnit=new BigDecimal("3.000"); line.unit="PCS";
        ErpMaterial material=new ErpMaterial(); material.id=9L; material.sku="WOOD-01"; material.unit="PCS";
        material.active=true; material.openingStock=new BigDecimal("10.000");
        ErpStockMovement previous=new ErpStockMovement(); previous.id=77L; previous.materialId=9L;
        previous.reference="PROD:FT-12345678:9"; previous.movementType="PRODUCTION_ISSUE";
        previous.quantityDelta=new BigDecimal("-2.000");
        when(orders.findByIdForUpdate(4L)).thenReturn(Optional.of(order));
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(line));
        when(materials.findByIdForUpdate(9L)).thenReturn(Optional.of(material));
        when(movements.findByIdempotencyKey(anyString())).thenReturn(Optional.of(previous));
        var request=new ErpProductionConsumptionController.IssueRequest(); request.requestId="same-request";
        request.productCode="TABLE-01"; request.materialId=9L; request.quantity=new BigDecimal("2.000");
        var result=controller.issue(4L,request);
        assertEquals(true,result.get("idempotentReplay")); assertEquals(77L,result.get("movementId"));
        verify(movements,never()).save(any());
    }

}