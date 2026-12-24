package in.fabritrack.controller;

import in.fabritrack.model.ErpFinishedGoodsMovement;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpFinishedGoodsMovementRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/erp")
public class ErpFinishedGoodsController {
    private final ErpProductionOrderRepository orders;
    private final ErpFinishedGoodsMovementRepository finishedGoods;

    public ErpFinishedGoodsController(ErpProductionOrderRepository orders,
            ErpFinishedGoodsMovementRepository finishedGoods) {
        this.orders=orders; this.finishedGoods=finishedGoods;
    }

    @PostMapping("/production-orders/{orderId}/finished-goods")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ErpFinishedGoodsMovement receive(@PathVariable Long orderId, @RequestBody ReceiveRequest request) {
        ErpProductionOrder order=orders.findByIdForUpdate(orderId)
                .orElseThrow(()->missing("Production order not found"));
        if (!Set.of("IN_PROGRESS","COMPLETED").contains(order.status))
            throw conflict("Finished goods can be received only for in-progress or completed orders");
        if (request.productCode==null || request.productCode.isBlank()
                || request.quantity==null || request.quantity.signum()<=0
                || request.quantity.scale()>3 || request.quantity.precision()>14)
            throw bad("Product code and positive quantity (up to 3 decimal places) are required");
        String code=request.productCode.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9._-]{2,60}"))
            throw bad("Invalid product code");
        List<ErpFinishedGoodsMovement> orderMovements=finishedGoods.findByProductionOrderIdOrderByCreatedAtDesc(orderId);
        boolean differentProductAlreadyReceived=orderMovements.stream()
                .filter(x->"RECEIPT".equals(x.movementType))
                .anyMatch(x->x.productCode==null || !code.equalsIgnoreCase(x.productCode));
        if (differentProductAlreadyReceived)
            throw conflict("A production order can receive finished goods for only one product code");
        BigDecimal alreadyReceived=orderMovements.stream()
                .filter(x->"RECEIPT".equals(x.movementType))
                .map(x->x.quantityDelta).reduce(BigDecimal.ZERO,BigDecimal::add);
        if (alreadyReceived.add(request.quantity).compareTo(order.quantity)>0)
            throw conflict("Finished quantity cannot exceed production order quantity");
        if (request.notes!=null && request.notes.trim().length()>500)
            throw bad("Notes cannot exceed 500 characters");
        ErpFinishedGoodsMovement movement=new ErpFinishedGoodsMovement();
        movement.productionOrderId=orderId; movement.productCode=code;
        movement.productName=order.productName; movement.businessUnit=order.businessUnit;
        movement.quantityDelta=request.quantity; movement.unit=order.unit;
        movement.movementType="RECEIPT";
        movement.reference="FG:"+order.orderNumber+":"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
        movement.notes=request.notes==null?"":request.notes.trim();
        return finishedGoods.save(movement);
    }

    @GetMapping("/finished-goods")
    public List<FinishedGoodsBalance> inventory() {
        Map<String,FinishedGoodsBalance> balances=new TreeMap<>();
        for (ErpFinishedGoodsMovement movement:finishedGoods.findAll()) {
            String key=movement.productCode.toUpperCase(Locale.ROOT);
            FinishedGoodsBalance balance=balances.computeIfAbsent(key,k->{
                FinishedGoodsBalance b=new FinishedGoodsBalance();
                b.productCode=movement.productCode; b.productName=movement.productName;
                b.businessUnit=movement.businessUnit; b.unit=movement.unit; b.quantity=BigDecimal.ZERO;
                return b;
            });
            balance.quantity=balance.quantity.add(movement.quantityDelta);
        }
        return new ArrayList<>(balances.values());
    }

    @GetMapping("/production-orders/{orderId}/finished-goods")
    public List<ErpFinishedGoodsMovement> byOrder(@PathVariable Long orderId) {
        if(!orders.existsById(orderId)) throw missing("Production order not found");
        return finishedGoods.findByProductionOrderIdOrderByCreatedAtDesc(orderId);
    }

    public static class ReceiveRequest { public String productCode; public BigDecimal quantity; public String notes; }
    public static class FinishedGoodsBalance {
        public String productCode; public String productName; public String businessUnit;
        public String unit; public BigDecimal quantity;
    }
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}