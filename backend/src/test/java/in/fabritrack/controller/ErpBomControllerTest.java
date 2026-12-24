package in.fabritrack.controller;

import in.fabritrack.model.ErpBomLine;
import in.fabritrack.model.ErpMaterial;
import in.fabritrack.repo.ErpBomLineRepository;
import in.fabritrack.repo.ErpMaterialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ErpBomControllerTest {
    private ErpBomLineRepository bomLines;
    private ErpMaterialRepository materials;
    private ErpBomController controller;

    @BeforeEach
    void setUp() {
        bomLines = mock(ErpBomLineRepository.class);
        materials = mock(ErpMaterialRepository.class);
        controller = new ErpBomController(bomLines, materials);
    }

    @Test
    void createsValidFurnitureBomLine() {
        ErpBomLine line = new ErpBomLine();
        line.productCode = " wardrobe-2d ";
        line.productName = "Two door wardrobe";
        line.businessUnit = "furniture";
        line.materialId = 12L;
        line.quantityPerUnit = new BigDecimal("2.500");
        line.unit = "sheet";

        ErpMaterial material = new ErpMaterial();
        material.active = true;
        when(materials.findById(12L)).thenReturn(Optional.of(material));
        when(bomLines.existsByProductCodeIgnoreCaseAndMaterialId("WARDROBE-2D", 12L)).thenReturn(false);
        when(bomLines.save(any(ErpBomLine.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ErpBomLine saved = controller.create(line);

        assertEquals("WARDROBE-2D", saved.productCode);
        assertEquals("FURNITURE", saved.businessUnit);
        assertEquals("SHEET", saved.unit);
        verify(bomLines).save(line);
    }

    @Test
    void rejectsDuplicateMaterialForProduct() {
        ErpBomLine line = new ErpBomLine();
        line.productCode = "GATE-01";
        line.productName = "Steel gate";
        line.businessUnit = "STEEL";
        line.materialId = 3L;
        line.quantityPerUnit = BigDecimal.ONE;
        line.unit = "KG";

        ErpMaterial material = new ErpMaterial();
        material.active = true;
        when(materials.findById(3L)).thenReturn(Optional.of(material));
        when(bomLines.existsByProductCodeIgnoreCaseAndMaterialId("GATE-01", 3L)).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.create(line));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(bomLines, never()).save(any());
    }

    @Test
    void rejectsInactiveMaterial() {
        ErpBomLine line = new ErpBomLine();
        line.productCode = "WINDOW-01";
        line.productName = "Sliding window";
        line.businessUnit = "ALUMINIUM";
        line.materialId = 4L;
        line.quantityPerUnit = BigDecimal.ONE;
        line.unit = "LENGTH";

        ErpMaterial material = new ErpMaterial();
        material.active = false;
        when(materials.findById(4L)).thenReturn(Optional.of(material));

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.create(line));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(bomLines, never()).save(any());
    }
}