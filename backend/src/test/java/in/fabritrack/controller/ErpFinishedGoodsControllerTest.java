package in.fabritrack.controller;

import in.fabritrack.model.ErpFinishedGoodsMovement;
import in.fabritrack.model.ErpProductionOrder;
import in.fabritrack.repo.ErpFinishedGoodsMovementRepository;
import in.fabritrack.repo.ErpProductionOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErpFinishedGoodsControllerTest {
    private ErpProductionOrderRepository orders;
    private ErpFinishedGoodsMovementRepository goods;
    private ErpFinishedGoodsController controller;

    @BeforeEach void setUp() {
        orders=mock(ErpProductionOrderRepository.class);
        goods=mock(ErpFinishedGoodsMovementRepository.class);
        controller=new ErpFinishedGoodsController(orders,goods);
    }

    @Test void recordsFinishedGoodsReceipt() {
        ErpProductionOrder order=order();
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        when(goods.findByProductionOrderIdOrderByCreatedAtDesc(12L)).thenReturn(List.of());
        when(goods.save(any(ErpFinishedGoodsMovement.class))).thenAnswer(invocation->invocation.getArgument(0));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="chair-01"; request.quantity=new BigDecimal("3.000");
        var saved=controller.receive(12L,request);
        assertEquals("CHAIR-01",saved.productCode);
        assertEquals(new BigDecimal("3.000"),saved.quantityDelta);
        assertEquals("RECEIPT",saved.movementType);
        verify(goods).save(any(ErpFinishedGoodsMovement.class));
    }

    @Test void preventsReceiptAboveProductionOrderQuantity() {
        ErpProductionOrder order=order();
        ErpFinishedGoodsMovement previous=new ErpFinishedGoodsMovement();
        previous.movementType="RECEIPT"; previous.quantityDelta=new BigDecimal("8.000");
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        when(goods.findByProductionOrderIdOrderByCreatedAtDesc(12L)).thenReturn(List.of(previous));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR-01"; request.quantity=new BigDecimal("3.000");
        assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));
        verify(goods,never()).save(any());
    }

    @Test void rejectsDifferentProductCodeForSameProductionOrder() {
        ErpProductionOrder order=order();
        ErpFinishedGoodsMovement previous=new ErpFinishedGoodsMovement();
        previous.movementType="RECEIPT"; previous.productCode="CHAIR-01";
        previous.quantityDelta=new BigDecimal("2.000");
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        when(goods.findByProductionOrderIdOrderByCreatedAtDesc(12L)).thenReturn(List.of(previous));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR-02"; request.quantity=new BigDecimal("1.000");

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));

        assertEquals(org.springframework.http.HttpStatus.CONFLICT,error.getStatusCode());
        verify(goods,never()).save(any());
    }

    @Test void rejectsZeroQuantity() {
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order()));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR-01"; request.quantity=BigDecimal.ZERO;
        assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));
        verify(goods,never()).save(any());
    }

    private ErpProductionOrder order() {
        ErpProductionOrder order=new ErpProductionOrder(); order.id=12L;
        order.orderNumber="FT-00012"; order.productName="Wooden Chair";
        order.businessUnit="FURNITURE"; order.quantity=new BigDecimal("10.000");
        order.unit="PCS"; order.status="IN_PROGRESS"; return order;
    }
    @Test void rejectsFinishedGoodsForCancelledOrder() {
        ErpProductionOrder order=order(); order.status="CANCELLED";
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR-01"; request.quantity=new BigDecimal("1.000");
        assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));
        verify(goods,never()).save(any());
    }

    @Test void rejectsFinishedGoodsQuantityWithMoreThanThreeDecimalPlaces() {
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order()));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR-01"; request.quantity=new BigDecimal("1.0001");
        assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));
        verify(goods,never()).save(any());
    }
    @Test void rejectsMalformedFinishedGoodsProductCode() {
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order()));
        var request=new ErpFinishedGoodsController.ReceiveRequest();
        request.productCode="CHAIR 01"; request.quantity=new BigDecimal("1.000");
        assertThrows(ResponseStatusException.class,()->controller.receive(12L,request));
        verify(goods,never()).save(any());
    }
}
