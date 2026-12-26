package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpMaterialRequirementControllerTest {
    private ErpBomLineRepository bom;
    private ErpMaterialRepository materials;
    private ErpStockMovementRepository movements;
    private ErpMaterialRequirementController controller;

    @BeforeEach void setUp() {
        bom=mock(ErpBomLineRepository.class);
        materials=mock(ErpMaterialRepository.class);
        movements=mock(ErpStockMovementRepository.class);
        controller=new ErpMaterialRequirementController(bom,materials,movements);
    }

    @Test void calculatesRequiredMaterialAndShortageFromBomAndStock() {
        ErpBomLine component=new ErpBomLine(); component.id=1L; component.productCode="TABLE-01";
        component.productName="Dining Table"; component.businessUnit="FURNITURE";
        component.materialId=7L; component.quantityPerUnit=new BigDecimal("2.500"); component.unit="KG";
        ErpMaterial material=new ErpMaterial(); material.id=7L; material.sku="STEEL-01";
        material.name="Steel"; material.openingStock=new BigDecimal("4.000");
        material.unitCost=new BigDecimal("10.00"); material.active=true;
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("TABLE-01")).thenReturn(List.of(component));
        when(materials.findById(7L)).thenReturn(Optional.of(material));
        when(movements.findByMaterialIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());

        ErpMaterialRequirementController.RequirementRequest request=new ErpMaterialRequirementController.RequirementRequest();
        request.productCode="TABLE-01"; request.quantity=new BigDecimal("3.000");
        var result=controller.calculate(request);

        assertEquals(Boolean.FALSE,result.get("allMaterialsAvailable"));
        assertEquals(new BigDecimal("75.00"),result.get("estimatedMaterialCost"));
        @SuppressWarnings("unchecked")
        List<java.util.Map<String,Object>> rows=(List<java.util.Map<String,Object>>)result.get("requirements");
        assertEquals(new BigDecimal("7.500"),rows.get(0).get("requiredQuantity"));
        assertEquals(new BigDecimal("3.500"),rows.get(0).get("shortageQuantity"));
    }

    @Test void rejectsZeroProductionQuantity() {
        ErpMaterialRequirementController.RequirementRequest request=new ErpMaterialRequirementController.RequirementRequest();
        request.productCode="TABLE-01"; request.quantity=BigDecimal.ZERO;
        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.calculate(request));
        assertEquals(HttpStatus.BAD_REQUEST,error.getStatusCode());
        verifyNoInteractions(bom,materials,movements);
    }

    @Test void returnsNotFoundWhenProductHasNoBom() {
        when(bom.findByProductCodeIgnoreCaseOrderByIdAsc("UNKNOWN")).thenReturn(List.of());
        ErpMaterialRequirementController.RequirementRequest request=new ErpMaterialRequirementController.RequirementRequest();
        request.productCode="UNKNOWN"; request.quantity=BigDecimal.ONE;
        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.calculate(request));
        assertEquals(HttpStatus.NOT_FOUND,error.getStatusCode());
    }
}