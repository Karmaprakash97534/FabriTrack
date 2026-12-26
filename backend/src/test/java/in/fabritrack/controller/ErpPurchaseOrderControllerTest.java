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
    private ErpCashTransactionRepository cashTransactions;

    @BeforeEach void setUp() {
        orders=mock(ErpPurchaseOrderRepository.class);
        lines=mock(ErpPurchaseOrderLineRepository.class);
        suppliers=mock(ErpSupplierRepository.class);
        materials=mock(ErpMaterialRepository.class);
        movements=mock(ErpStockMovementRepository.class);
        cashTransactions=mock(ErpCashTransactionRepository.class);
        controller=new ErpPurchaseOrderController(orders,lines,suppliers,materials,movements);
        controller.setCashTransactions(cashTransactions);
    }

    @Test void receivingGoodsCreatesStockReceiptAndUpdatesOrderStatus() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L; order.poNumber="PO-TEST"; order.status="ORDERED";
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.id=4L; line.purchaseOrderId=9L;
        line.materialId=2L; line.orderedQuantity=new BigDecimal("10.000"); line.receivedQuantity=BigDecimal.ZERO;
        ErpMaterial material=new ErpMaterial(); material.id=2L;
        when(orders.findByIdForUpdate(9L)).thenReturn(Optional.of(order));
        when(lines.findById(4L)).thenReturn(Optional.of(line));
        when(materials.findByIdForUpdate(2L)).thenReturn(Optional.of(material));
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
        when(orders.findByIdForUpdate(9L)).thenReturn(Optional.of(order));
        when(lines.findById(4L)).thenReturn(Optional.of(line));
        ErpPurchaseOrderController.ReceiveItem request=new ErpPurchaseOrderController.ReceiveItem();
        request.lineId=4L; request.quantity=new BigDecimal("2.000");

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.receive(9L,request));

        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(movements,never()).save(any());
    }

    @Test void partialReceiptKeepsOrderPartiallyReceivedAndDoesNotOverReceive() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L; order.poNumber="PO-PARTIAL"; order.status="ORDERED";
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.id=4L; line.purchaseOrderId=9L;
        line.materialId=2L; line.orderedQuantity=new BigDecimal("10.000"); line.receivedQuantity=new BigDecimal("2.000");
        ErpMaterial material=new ErpMaterial(); material.id=2L;
        when(orders.findByIdForUpdate(9L)).thenReturn(Optional.of(order));
        when(lines.findById(4L)).thenReturn(Optional.of(line));
        when(materials.findByIdForUpdate(2L)).thenReturn(Optional.of(material));
        when(lines.findByPurchaseOrderIdOrderByIdAsc(9L)).thenReturn(List.of(line));
        when(orders.save(any())).thenAnswer(i->i.getArgument(0));
        when(lines.save(any())).thenAnswer(i->i.getArgument(0));

        ErpPurchaseOrderController.ReceiveItem request=new ErpPurchaseOrderController.ReceiveItem();
        request.lineId=4L; request.quantity=new BigDecimal("3.000");
        controller.receive(9L,request);

        assertEquals("PARTIALLY_RECEIVED",order.status);
        assertEquals(new BigDecimal("5.000"),line.receivedQuantity);
        verify(movements).save(any(ErpStockMovement.class));
    }

    @Test void cancelledPurchaseOrderCannotReceiveGoods() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L; order.status="CANCELLED";
        when(orders.findByIdForUpdate(9L)).thenReturn(Optional.of(order));
        ErpPurchaseOrderController.ReceiveItem request=new ErpPurchaseOrderController.ReceiveItem();
        request.lineId=4L; request.quantity=BigDecimal.ONE;

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.receive(9L,request));

        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(movements,never()).save(any());
    }

    @Test void preventsCancellingPurchaseOrderAfterPartialReceipt() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=9L;
        ErpPurchaseOrderLine line=new ErpPurchaseOrderLine(); line.receivedQuantity=BigDecimal.ONE;
        when(orders.findByIdForUpdate(9L)).thenReturn(Optional.of(order));
        when(lines.findByPurchaseOrderIdOrderByIdAsc(9L)).thenReturn(List.of(line));

        ResponseStatusException error=assertThrows(ResponseStatusException.class,()->controller.cancel(9L));

        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        verify(orders,never()).save(any());
    }
    @Test void supplierPaymentUpdatesOrderAndCashBook() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=12L; order.poNumber="PO-PAY"; order.supplierId=5L;
        order.totalAmount=new BigDecimal("1000.00"); order.paidAmount=BigDecimal.ZERO;
        ErpSupplier supplier=new ErpSupplier(); supplier.id=5L; supplier.name="Steel Supplier";
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        when(suppliers.findById(5L)).thenReturn(Optional.of(supplier));
        when(orders.save(any())).thenAnswer(i->i.getArgument(0));
        ErpPurchaseOrderController.SupplierPayment payment=new ErpPurchaseOrderController.SupplierPayment();
        payment.amount=new BigDecimal("250.00"); payment.paymentMethod="UPI"; payment.reference="UPI-123";
        controller.paySupplier(12L,payment);
        assertEquals(new BigDecimal("250.00"),order.paidAmount);
        assertEquals("PARTIALLY_PAID",order.paymentStatus);
        verify(cashTransactions).save(argThat(tx->"OUT".equals(tx.direction)&&"PURCHASE_ORDER".equals(tx.sourceType)
          &&"Steel Supplier".equals(tx.counterparty)&&tx.amount.compareTo(new BigDecimal("250.00"))==0&&"UPI".equals(tx.paymentMethod)));
    }
    @Test void rejectsSupplierPaymentAboveOutstanding() {
        ErpPurchaseOrder order=new ErpPurchaseOrder(); order.id=12L; order.supplierId=5L;
        order.totalAmount=new BigDecimal("100.00"); order.paidAmount=new BigDecimal("80.00");
        when(orders.findByIdForUpdate(12L)).thenReturn(Optional.of(order));
        ErpPurchaseOrderController.SupplierPayment payment=new ErpPurchaseOrderController.SupplierPayment();
        payment.amount=new BigDecimal("30.00");
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->controller.paySupplier(12L,payment)).getStatusCode());
        verify(cashTransactions,never()).save(any());
    }

}