package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderLineRepository lines;
    private final SupplierRepository suppliers;
    private final InventoryMaterialRepository materials;

    public PurchaseOrderController(PurchaseOrderRepository orders, PurchaseOrderLineRepository lines,
            SupplierRepository suppliers, InventoryMaterialRepository materials) {
        this.orders = orders;
        this.lines = lines;
        this.suppliers = suppliers;
        this.materials = materials;
    }

    public record LineRequest(
        @NotNull @Positive Long materialId,
        @NotNull @DecimalMin("0.001") @Digits(integer = 11, fraction = 3) BigDecimal quantity,
        @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal unitPrice
    ) {}

    public record CreateRequest(
        @NotBlank @Size(max = 40) String orderNumber,
        @NotNull @Positive Long supplierId,
        LocalDate orderDate,
        LocalDate expectedDeliveryDate,
        @Size(max = 500) String notes,
        @NotEmpty @Size(max = 100) List<@Valid LineRequest> items
    ) {}

    public record StatusRequest(@NotBlank String status) {}

    @GetMapping
    public List<Map<String, Object>> list() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable Long id) {
        return view(orders.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found")));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> create(@Valid @RequestBody CreateRequest request) {
        String number = request.orderNumber().trim().toUpperCase(Locale.ROOT);
        if (orders.existsByOrderNumberIgnoreCase(number)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Purchase order number already exists");
        }
        Supplier supplier = suppliers.findById(request.supplierId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found"));
        if (!supplier.active) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive supplier cannot be used");
        }

        PurchaseOrder order = new PurchaseOrder();
        order.orderNumber = number;
        order.supplierId = supplier.id;
        order.orderDate = request.orderDate() == null ? LocalDate.now() : request.orderDate();
        order.expectedDeliveryDate = request.expectedDeliveryDate();
        if (order.expectedDeliveryDate != null && order.expectedDeliveryDate.isBefore(order.orderDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected delivery date cannot be before order date");
        }
        order.notes = clean(request.notes());

        BigDecimal total = BigDecimal.ZERO;
        List<PurchaseOrderLine> savedLines = new ArrayList<>();
        for (LineRequest item : request.items()) {
            InventoryMaterial material = materials.findById(item.materialId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Material not found: " + item.materialId()));
            if (!material.active) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive material cannot be ordered: " + material.sku);
            }
            BigDecimal quantity = item.quantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal unitPrice = item.unitPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            total = total.add(lineTotal);
            PurchaseOrderLine line = new PurchaseOrderLine();
            line.materialId = material.id;
            line.quantity = quantity;
            line.unitPrice = unitPrice;
            line.lineTotal = lineTotal;
            savedLines.add(line);
        }
        order.totalAmount = total.setScale(2, RoundingMode.HALF_UP);
        PurchaseOrder saved = orders.save(order);
        for (PurchaseOrderLine line : savedLines) {
            line.purchaseOrderId = saved.id;
        }
        lines.saveAll(savedLines);
        return view(saved);
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public Map<String, Object> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        PurchaseOrder order = orders.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
        String next = request.status().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ORDERED", "CANCELLED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ORDERED or CANCELLED");
        }
        if (!"DRAFT".equals(order.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft purchase orders can change status");
        }
        order.status = next;
        orders.save(order);
        return view(order);
    }

    private Map<String, Object> view(PurchaseOrder order) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", order.id);
        result.put("orderNumber", order.orderNumber);
        result.put("supplierId", order.supplierId);
        result.put("status", order.status);
        result.put("orderDate", order.orderDate);
        result.put("expectedDeliveryDate", order.expectedDeliveryDate);
        result.put("totalAmount", order.totalAmount);
        result.put("notes", order.notes);
        result.put("createdAt", order.createdAt);
        result.put("items", lines.findByPurchaseOrderIdOrderByIdAsc(order.id));
        return result;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
