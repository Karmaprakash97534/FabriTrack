package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/grn")
public class GoodsReceivedNoteController {
    private final GoodsReceivedNoteRepository grns;
    private final GoodsReceivedNoteLineRepository grnLines;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderLineRepository orderLines;
    private final InventoryWarehouseRepository warehouses;
    private final InventoryMaterialRepository materials;
    private final StockMovementRepository movements;

    public GoodsReceivedNoteController(GoodsReceivedNoteRepository grns,
            GoodsReceivedNoteLineRepository grnLines, PurchaseOrderRepository orders,
            PurchaseOrderLineRepository orderLines, InventoryWarehouseRepository warehouses,
            InventoryMaterialRepository materials, StockMovementRepository movements) {
        this.grns = grns;
        this.grnLines = grnLines;
        this.orders = orders;
        this.orderLines = orderLines;
        this.warehouses = warehouses;
        this.materials = materials;
        this.movements = movements;
    }

    public record ItemRequest(
        @NotNull @Positive Long purchaseOrderLineId,
        @NotNull @DecimalMin("0.001") @Digits(integer = 11, fraction = 3) BigDecimal receivedQuantity
    ) {}
    public record CreateRequest(
        @NotBlank @Size(max = 40) String grnNumber,
        @NotNull @Positive Long purchaseOrderId,
        @NotNull @Positive Long warehouseId,
        LocalDate receivedDate,
        @Size(max = 500) String notes,
        @NotEmpty @Size(max = 100) List<@Valid ItemRequest> items
    ) {}

    @GetMapping
    public List<Map<String, Object>> list() {
        return grns.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable Long id) {
        return view(grns.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "GRN not found")));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> create(@Valid @RequestBody CreateRequest request) {
        String number = request.grnNumber().trim().toUpperCase(Locale.ROOT);
        if (grns.existsByGrnNumberIgnoreCase(number)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "GRN number already exists");
        }
        PurchaseOrder order = orders.findById(request.purchaseOrderId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
        if (!"ORDERED".equals(order.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "GRN can be created only for an ORDERED purchase order");
        }
        InventoryWarehouse warehouse = warehouses.findById(request.warehouseId()).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        if (!warehouse.active) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive warehouse cannot receive stock");
        }

        Set<Long> seen = new HashSet<>();
        List<GoodsReceivedNoteLine> savedLines = new ArrayList<>();
        for (ItemRequest item : request.items()) {
            if (!seen.add(item.purchaseOrderLineId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A purchase order line can appear only once per GRN");
            }
            PurchaseOrderLine poLine = orderLines.findById(item.purchaseOrderLineId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order line not found"));
            if (!Objects.equals(poLine.purchaseOrderId, order.id)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Purchase order line does not belong to this order");
            }
            BigDecimal quantity = item.receivedQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal alreadyReceived = safe(poLine.receivedQuantity);
            if (alreadyReceived.add(quantity).compareTo(poLine.quantity) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Received quantity exceeds remaining quantity for purchase order line " + poLine.id);
            }
            GoodsReceivedNoteLine line = new GoodsReceivedNoteLine();
            line.purchaseOrderLineId = poLine.id;
            line.receivedQuantity = quantity;
            savedLines.add(line);
        }

        GoodsReceivedNote grn = new GoodsReceivedNote();
        grn.grnNumber = number;
        grn.purchaseOrderId = order.id;
        grn.warehouseId = warehouse.id;
        grn.receivedDate = request.receivedDate() == null ? LocalDate.now() : request.receivedDate();
        grn.notes = clean(request.notes());
        GoodsReceivedNote saved = grns.save(grn);
        for (GoodsReceivedNoteLine line : savedLines) line.goodsReceivedNoteId = saved.id;
        grnLines.saveAll(savedLines);
        return view(saved);
    }

    @PostMapping("/{id}/post")
    @Transactional
    public Map<String, Object> post(@PathVariable Long id) {
        GoodsReceivedNote grn = grns.findByIdForUpdate(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "GRN not found"));
        if ("POSTED".equals(grn.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "GRN has already been posted");
        }
        if (!"DRAFT".equals(grn.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft GRNs can be posted");
        }

        // Serialize all receipts against the same PO so concurrent GRNs cannot over-receive.
        PurchaseOrder order = orders.findByIdForUpdate(grn.purchaseOrderId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
        if (!"ORDERED".equals(order.status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Purchase order is not in ORDERED status");
        }
        InventoryWarehouse warehouse = warehouses.findById(grn.warehouseId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        if (!warehouse.active) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Warehouse is inactive");
        }

        List<GoodsReceivedNoteLine> receiptLines = grnLines.findByGoodsReceivedNoteIdOrderByIdAsc(grn.id);
        if (receiptLines.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "GRN has no receipt lines");
        }
        for (GoodsReceivedNoteLine receipt : receiptLines) {
            PurchaseOrderLine poLine = orderLines.findById(receipt.purchaseOrderLineId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order line not found"));
            if (!Objects.equals(poLine.purchaseOrderId, order.id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "GRN line is linked to a different purchase order");
            }
            BigDecimal received = safe(poLine.receivedQuantity);
            if (received.add(receipt.receivedQuantity).compareTo(poLine.quantity) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot post: received quantity would exceed ordered quantity for line " + poLine.id);
            }
            InventoryMaterial material = materials.findByIdForUpdate(poLine.materialId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory material not found"));
            if (!material.active) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive material cannot be received: " + material.sku);
            }

            poLine.receivedQuantity = received.add(receipt.receivedQuantity).setScale(3, RoundingMode.HALF_UP);
            orderLines.save(poLine);

            StockMovement movement = new StockMovement();
            movement.materialId = material.id;
            movement.warehouseId = warehouse.id;
            movement.movementType = "IN";
            movement.quantity = receipt.receivedQuantity;
            movement.reference = grn.grnNumber;
            movement.notes = "Goods received against purchase order " + order.orderNumber
                + (grn.notes == null ? "" : " - " + grn.notes);
            movements.save(movement);
        }

        grn.status = "POSTED";
        grn.postedAt = LocalDateTime.now();
        grns.save(grn);
        return view(grn);
    }

    private Map<String, Object> view(GoodsReceivedNote grn) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", grn.id);
        result.put("grnNumber", grn.grnNumber);
        result.put("purchaseOrderId", grn.purchaseOrderId);
        result.put("warehouseId", grn.warehouseId);
        result.put("status", grn.status);
        result.put("receivedDate", grn.receivedDate);
        result.put("notes", grn.notes);
        result.put("createdAt", grn.createdAt);
        result.put("postedAt", grn.postedAt);
        result.put("items", grnLines.findByGoodsReceivedNoteIdOrderByIdAsc(grn.id));
        return result;
    }

    private static BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
