package com.logistpulse.lab.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.logistpulse.lab.api.ApiException;
import com.logistpulse.lab.api.dto.OrderInput;
import com.logistpulse.lab.api.dto.PackLine;
import com.logistpulse.lab.domain.PurchaseStatus;
import com.logistpulse.lab.domain.StockItem;
import com.logistpulse.lab.repo.InventoryEventRepository;
import com.logistpulse.lab.repo.PackingJobRepository;
import com.logistpulse.lab.repo.PurchaseOrderRepository;
import com.logistpulse.lab.repo.StockItemRepository;
import com.logistpulse.lab.repo.StockMovementRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Reglas de inventario verificadas contra H2 y transacciones reales del servicio.
 * Cada prueba crea sus propios SKU, pedidos y claves para evitar estado compartido.
 * Las lecturas posteriores comprueban el saldo persistido tras confirmar o revertir.
 */
@SpringBootTest(properties = "lab.outbox.interval-ms=3600000")
class InventoryServiceTest {

    @Autowired InventoryService inventory;
    @Autowired OrderService orderService;
    @Autowired StockItemRepository stock;
    @Autowired StockMovementRepository movements;
    @Autowired PurchaseOrderRepository purchases;
    @Autowired PackingJobRepository jobs;
    @Autowired InventoryEventRepository events;

    @Test
    void receiptWithSameKeyAddsStockOnlyOnce() {
        StockItem item = item(1, 12);
        String sku = item.getSku();
        String k = key();

        var first = inventory.registerMovement(k, sku, "RECEIPT", 5, "recepcion-prueba");
        var second = inventory.registerMovement(k, sku, "RECEIPT", 5, "recepcion-prueba");

        assertThat(first.created()).isTrue();
        assertThat(second.created()).isFalse();
        assertThat(second.value().getSku()).isEqualTo(first.value().getSku());
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(17);
        assertThat(movements.findAll())
                .filteredOn(m -> sku.equals(m.getSku())).hasSize(1);
        assertThat(movements.findByIdempotencyKey(k).orElseThrow().getQty()).isEqualTo(5);
    }

    @Test
    void adjustmentCannotLeaveNegativeStock() {
        StockItem item = item(1, 4);
        String sku = item.getSku();

        expectStatus(409, () -> inventory.registerMovement(
                key(), sku, "ADJUST", -5, "ajuste-prueba"));

        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(4);
        assertThat(movements.findAll())
                .filteredOn(m -> sku.equals(m.getSku())).isEmpty();
        assertThat(events.findAll())
                .filteredOn(e -> e.getPayload().contains(sku)).isEmpty();
    }

    @Test
    void purchaseRequiresApprovalAndCannotBeReceivedTwice() {
        StockItem item = item(1, 12);
        String sku = item.getSku();
        String k = key();

        var first = inventory.proposePurchaseOrder(k, sku, 7, "equipo-prueba");
        var repeated = inventory.proposePurchaseOrder(k, sku, 7, "equipo-prueba");
        Long id = first.value().getId();

        assertThat(first.created()).isTrue();
        assertThat(repeated.created()).isFalse();
        assertThat(repeated.value().getId()).isEqualTo(id);
        assertThat(first.value().getStatus()).isEqualTo(PurchaseStatus.PROPOSED);
        expectStatus(409, () -> inventory.receive(id));
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(12);

        var approved = inventory.approve(id, "pablo-prueba");
        assertThat(approved.getStatus()).isEqualTo(PurchaseStatus.APPROVED);
        assertThat(approved.getApprovedBy()).isEqualTo("pablo-prueba");
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(12);

        var received = inventory.receive(id);
        assertThat(received.getStatus()).isEqualTo(PurchaseStatus.RECEIVED);
        assertThat(received.getReceivedAt()).isNotNull();
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(19);

        expectStatus(409, () -> inventory.receive(id));
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(19);
        assertThat(movements.findAll())
                .filteredOn(m -> sku.equals(m.getSku())).hasSize(1);
        assertThat(events.findAll())
                .filteredOn(e -> "purchase.received".equals(e.getType())
                        && e.getPayload().contains(sku))
                .hasSize(1);
    }

    @Test
    void purchaseApprovalRequiresAnApprover() {
        StockItem item = item(1, 12);
        var proposed = inventory.proposePurchaseOrder(key(), item.getSku(), 3, null);
        Long id = proposed.value().getId();

        expectStatus(400, () -> inventory.approve(id, " "));

        var stored = purchases.findById(id).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(PurchaseStatus.PROPOSED);
        assertThat(stored.getApprovedBy()).isNull();
        assertThat(inventory.getStock(item.getSku()).getOnHand()).isEqualTo(12);
    }

    @Test
    void suggestionsConsiderOpenPurchasesWithoutCreatingMoreOrders() {
        StockItem item = item(1, 5); // minimo 10, maximo 30: faltan 25 unidades
        String sku = item.getSku();
        long before = purchases.count();

        var suggestion = inventory.suggestions().stream()
                .filter(s -> sku.equals(s.sku())).findFirst().orElseThrow();
        assertThat(suggestion.suggestedQty()).isEqualTo(25);
        assertThat(suggestion.onOrder()).isZero();
        assertThat(purchases.count()).isEqualTo(before);

        inventory.proposePurchaseOrder(key(), sku, 10, "equipo-prueba");
        long afterProposal = purchases.count();
        assertThat(inventory.suggestions()).noneMatch(s -> sku.equals(s.sku()));
        assertThat(purchases.count()).isEqualTo(afterProposal);
        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(5);
    }

    @Test
    void packingWithSameKeyDeductsStockOnlyOnce() {
        StockItem a = item(2, 10);
        StockItem b = item(3, 8);
        String orderCode = order();
        String k = key();
        var lines = List.of(new PackLine(a.getSku(), 2), new PackLine(b.getSku(), 1));

        var first = inventory.pack(k, orderCode, lines);
        var second = inventory.pack(k, orderCode, lines);

        assertThat(first.created()).isTrue();
        assertThat(second.created()).isFalse();
        assertThat(second.value().getId()).isEqualTo(first.value().getId());
        assertThat(inventory.getStock(a.getSku()).getOnHand()).isEqualTo(8);
        assertThat(inventory.getStock(b.getSku()).getOnHand()).isEqualTo(7);
        assertThat(first.value().getBoxCount()).isEqualTo(1);
        assertThat(first.value().getPieceVolume()).isEqualTo(7);
        assertThat(first.value().boxVolumes()).containsExactly(7);
        assertThat(jobs.findAll())
                .filteredOn(j -> orderCode.equals(j.getOrderCode())).hasSize(1);
        assertThat(movements.findAll())
                .filteredOn(m -> orderCode.equals(m.getRef())).hasSize(2);
        assertThat(events.findAll())
                .filteredOn(e -> "order.packed".equals(e.getType())
                        && e.getPayload().contains(orderCode))
                .hasSize(1);
    }

    @Test
    void shortageInSecondSkuDoesNotDeductAnyStock() {
        StockItem a = item(2, 10);
        StockItem b = item(3, 0);
        String orderCode = order();

        expectStatus(409, () -> inventory.pack(key(), orderCode,
                List.of(new PackLine(a.getSku(), 2), new PackLine(b.getSku(), 1))));

        assertThat(inventory.getStock(a.getSku()).getOnHand()).isEqualTo(10);
        assertThat(inventory.getStock(b.getSku()).getOnHand()).isZero();
        assertThat(jobs.findByOrderCode(orderCode)).isEmpty();
        assertThat(movements.findAll())
                .filteredOn(m -> orderCode.equals(m.getRef())).isEmpty();
        assertThat(events.findAll())
                .filteredOn(e -> e.getPayload().contains(orderCode)).isEmpty();
    }

    @Test
    void packingFailureRollsBackStockMovementsAndEvents() {
        // Una pieza de volumen 11 no cabe en la caja de capacidad 10.
        // El descuento provisional de 10 a 9 tambien genera stock.low:
        // ambos cambios deben desaparecer al revertir la transaccion.
        StockItem item = item(11, 10);
        String sku = item.getSku();
        String orderCode = order();

        expectStatus(422, () -> inventory.pack(key(), orderCode,
                List.of(new PackLine(sku, 1))));

        assertThat(inventory.getStock(sku).getOnHand()).isEqualTo(10);
        assertThat(jobs.findByOrderCode(orderCode)).isEmpty();
        assertThat(movements.findAll())
                .filteredOn(m -> sku.equals(m.getSku())).isEmpty();
        assertThat(events.findAll())
                .filteredOn(e -> e.getPayload().contains(sku)
                        || e.getPayload().contains(orderCode))
                .isEmpty();
    }

    private StockItem item(int volume, int onHand) {
        String sku = "TST-" + UUID.randomUUID().toString().substring(0, 8);
        return stock.saveAndFlush(new StockItem(
                sku, "Producto prueba", volume, 10, 30, 2, onHand));
    }

    private String order() {
        String code = "LP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        orderService.create(new OrderInput(code, "Cliente prueba inventario", 3, 0));
        return code;
    }

    private String key() {
        return UUID.randomUUID().toString();
    }

    private void expectStatus(int expected, Runnable action) {
        ApiException error = catchThrowableOfType(ApiException.class, action::run);
        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(expected);
    }
}
