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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ErpPurchaseOrderControllerTest {
    private ErpPurchaseOrderRepository orders;
    private ErpPurchaseOrderLineRepository lines;
    private ErpSupplierRepository suppliers;
    private ErpMaterialRepository materials;
    private ErpStockMovementRepository movements;
    private ErpPurchaseOrderController controller;

    @BeforeEach void setUp() {
        orders=mock(ErpPurchaseOrderRepository.class);
        lines=mock(ErpPurchaseOrderLineRepository.class);
        suppliers=mock(ErpSupplierRepository.class);
        materials=mock(ErpMaterialRepository.class);
        movements=mock(ErpStockMovementRepository.class);
        controller=new ErpPurchaseOrderController(orders,lines,suppliers,materials,movements);
    }

    @Test void receivingGoodsCreatesStockReceiptAndUpdatesOrderStatus() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L; order.poNumber="PO-TEST"; order.status="ORDERED";
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.id=4L; line.purchaseOrderId=9L;
        line.materialId=2L; line.orderedQuantity=new BigDecimal("10.000"); line.receivedQuantity=BigDecimal.ZERO;
        ErpMaterial material=new ErpMaterial(); material.id=2L;
        when(orders.findById(9L)).thenReturn(Optional.of(order));
        when(lines.findById(4L)).thenReturn(Optional.of(line));
        when(materials.findById(2L)).thenReturn(Optional.of(material));
        when(lines.findByPurchaseOrderIdOrderByIdAsc(9L)).thenReturn(List.of(line));
        when(orders.save(any())).thenAnswer(i->i.getArgument(0));
        when(lines.save(any())).thenAnswer(i->i.getArgument(0));

        ErpPurchaseOrderController.ReceiveItem request=new ErpPurchaseOrderController.ReceiveItem();
        request.lineId=4L; request.quantity=new BigDecimal("10.000");
        controller.receive(9L,request);

        assertEquals("RECEIVED",order.status);
        assertEquals(new BigDecimal("10.000"),line.receivedQuantity);
        verify(movements).save(argThat(m->m.materialId.equals(2L)
                && m.quantityDelta.compareTo(new BigDecimal("10.000"))==0
                && "PO-TEST".equals(m.reference)));
    }

    @Test void rejectsReceiptAboveOrderedQuantity() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L; order.status="ORDERED";
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.id=4L; line.purchaseOrderId=9L;
        line.orderedQuantity=new BigDecimal("5.000"); line.receivedQuantity=new BigDecimal("4.000");
        when(orders.findById(9L)).thenReturn(Optional.of(order));
        when(lines.findById(4L)).thenReturn(Optional.of(line));
        ErpPurchaseOrderController.ReceiveItem request=new ErpPurchaseOrderController.ReceiveItem();
        request.lineId=4L; request.quantity=new BigDecimal("2.000");

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.receive(9L,request));

        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(movements,never()).save(any());
    }

    @Test void preventsCancellingPurchaseOrderAfterPartialReceipt() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L;
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.receivedQuantity=BigDecimal.ONE;
        when(orders.findById(9L)).thenReturn(Optional.of(order));
        when(lines.findByPurchaseOrderIdOrderByIdAsc(9L)).thenReturn(List.of(line));

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.cancel(9L));

        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(orders,never()).save(any());
    }
}