package in.fabritrack.controller;

import in.fabritrack.model.ErpBomLine;
import in.fabritrack.model.ErpMaterial;
import in.fabritrack.repo.ErpBomLineRepository;
import in.fabritrack.repo.ErpMaterialRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/erp/bom")
public class ErpBomController {
    private final ErpBomLineRepository bomLines;
    private final ErpMaterialRepository materials;

    public ErpBomController(ErpBomLineRepository bomLines, ErpMaterialRepository materials) {
        this.bomLines = bomLines;
        this.materials = materials;
    }

    @GetMapping
    public List<ErpBomLine> list(@RequestParam(required = false) String productCode) {
        if (productCode == null || productCode.isBlank()) return bomLines.findAll();
        return bomLines.findByProductCodeIgnoreCaseOrderByIdAsc(productCode.trim());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ErpBomLine create(@RequestBody ErpBomLine line) {
        if (blank(line.productCode) || blank(line.productName) || blank(line.businessUnit)
                || blank(line.unit) || line.materialId == null || line.quantityPerUnit == null) {
            throw bad("Product code, product name, business unit, material, quantity and unit are required");
        }
        if (line.productCode.length() > 50 || line.productName.length() > 140 || line.unit.length() > 20) {
            throw bad("BOM field exceeds its maximum length");
        }
        String unit = line.businessUnit.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("FURNITURE", "CARPENTRY", "STEEL", "ALUMINIUM").contains(unit)) {
            throw bad("Business unit must be FURNITURE, CARPENTRY, STEEL or ALUMINIUM");
        }
        if (line.quantityPerUnit.signum() <= 0 || line.quantityPerUnit.scale() > 3
                || line.quantityPerUnit.precision() > 14) {
            throw bad("Quantity per unit must be positive with at most 3 decimal places");
        }
        ErpMaterial material = materials.findById(line.materialId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Material not found"));
        if (!material.active) throw bad("Inactive material cannot be added to a new BOM");
        String code = line.productCode.trim().toUpperCase(Locale.ROOT);
        if (bomLines.existsByProductCodeIgnoreCaseAndMaterialId(code, line.materialId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This material is already listed for the product");
        }
        line.id = null;
        line.productCode = code;
        line.productName = line.productName.trim();
        line.businessUnit = unit;
        line.unit = line.unit.trim().toUpperCase(Locale.ROOT);
        return bomLines.save(line);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!bomLines.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "BOM line not found");
        }
        bomLines.deleteById(id);
    }

    private boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}