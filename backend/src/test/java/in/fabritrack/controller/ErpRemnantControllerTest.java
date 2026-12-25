package in.fabritrack.controller;

import in.fabritrack.model.ErpMaterial;
import in.fabritrack.model.ErpRemnant;
import in.fabritrack.repo.ErpMaterialRepository;
import in.fabritrack.repo.ErpRemnantRepository;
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
    private ErpMaterial material;

    @BeforeEach void setUp(){
        remnants=mock(ErpRemnantRepository.class); materials=mock(ErpMaterialRepository.class);
        controller=new ErpRemnantController(remnants,materials);
        material=new ErpMaterial();material.id=12L;material.sku="ALU-40";material.name="Aluminium section";
        material.unit="MM";material.active=true;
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
}
