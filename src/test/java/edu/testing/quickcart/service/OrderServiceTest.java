package edu.testing.quickcart.service;

import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link OrderService}.
 *
 * These tests verify inventory validation, payment authorization,
 * reservation behavior, and the ordering of payment and inventory
 * operations.
 *
 * Inventory and payment dependencies are replaced with lightweight
 * test doubles so that OrderService behavior can be tested independently
 * of the real inventory implementation and payment provider.
 *
 * Test cases follow the OrderServiceTest table in the testing strategy.
 */
class OrderServiceTest {

    private static final String CUSTOMER_ID = "C1";
    private static final String PROVINCE = "ON";
    private static final LocalDate ORDER_DATE =
            LocalDate.of(2026, 9, 15);

    /**
     * Fake inventory implementation that tracks stock levels,
     * reservation counts, and the order in which operations occur.
     */
    private static class FakeInventory implements InventoryService {

        private final Map<String, Integer> stock = new HashMap<>();
        private final Map<String, Integer> reservationCounts = new HashMap<>();
        private final Map<String, Integer> reservedQuantities = new HashMap<>();
        private final List<String> events;

        /**
         * Creates fake inventory with the supplied initial stock.
         *
         * @param initialStock initial product stock levels
         * @param events shared operation log
         */
        FakeInventory(
                Map<String, Integer> initialStock,
                List<String> events
        ) {
            stock.putAll(initialStock);
            this.events = events;
        }

        /** Returns the current stock for a product. */
        @Override
        public int available(String productId) {
            return stock.getOrDefault(productId, 0);
        }

        /**
         * Reserves the requested quantity and records the operation.
         *
         * @param productId product being reserved
         * @param quantity quantity to reserve
         */
        @Override
        public void reserve(String productId, int quantity) {
            events.add("reserve:" + productId);

            stock.put(
                    productId,
                    available(productId) - quantity
            );

            reservationCounts.merge(productId, 1, Integer::sum);
            reservedQuantities.merge(productId, quantity, Integer::sum);
        }

        /** Returns how many times a product was reserved. */
        int reservationCount(String productId) {
            return reservationCounts.getOrDefault(productId, 0);
        }

        /** Returns the total quantity reserved for a product. */
        int reservedQuantity(String productId) {
            return reservedQuantities.getOrDefault(productId, 0);
        }
    }

    /**
     * Payment stub that returns a configured approval result
     * and records every authorization request.
     */
    private static class StubPaymentGateway implements PaymentGateway {

        private final boolean approve;
        private final List<String> events;

        private int calls;
        private String lastCustomerId;
        private BigDecimal lastAmount;

        /**
         * Creates a payment stub with a predetermined result.
         *
         * @param approve whether payment authorization should succeed
         * @param events shared operation log
         */
        StubPaymentGateway(boolean approve, List<String> events) {
            this.approve = approve;
            this.events = events;
        }

        /** Records and processes a payment authorization request. */
        @Override
        public boolean authorize(String customerId, BigDecimal amount) {
            calls++;
            lastCustomerId = customerId;
            lastAmount = amount;
            events.add("authorize");

            return approve;
        }
    }

    /** Creates a product for use in a test. */
    private static Product product(String id, String price) {
        return new Product(
                id,
                "Product " + id,
                money(price)
        );
    }

    /** Converts a string into a {@link BigDecimal}. */
    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    /** Creates an order service with fake inventory and payment dependencies. */
    private static OrderService service(
            FakeInventory inventory,
            StubPaymentGateway payment
    ) {
        return new OrderService(
                new PricingService(),
                inventory,
                payment
        );
    }

    /** Places a STANDARD customer order using the common test settings. */
    private static OrderResult place(
            OrderService service,
            List<CartItem> items
    ) {
        return service.placeOrder(
                CUSTOMER_ID,
                items,
                CustomerTier.STANDARD,
                null,
                PROVINCE,
                ORDER_DATE
        );
    }

    @Test
    @DisplayName("TC_OS_01 - Rejects an order when inventory is insufficient")
    void shouldRejectOrderWhenInventoryIsInsufficient() {
        List<String> events = new ArrayList<>();

        Product product = product("P1", "10.00");
        FakeInventory inventory = new FakeInventory(
                Map.of("P1", 4),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 5))
        );

        assertAll(
                () -> assertEquals(
                        OrderResult.Status.OUT_OF_STOCK,
                        result.status(),
                        "Order status"
                ),
                () -> assertEquals(
                        4,
                        inventory.available("P1"),
                        "Stock must remain unchanged"
                ),
                () -> assertEquals(
                        0,
                        inventory.reservationCount("P1"),
                        "No inventory reservation should occur"
                ),
                () -> assertEquals(
                        0,
                        payment.calls,
                        "Payment must not be authorized"
                ),
                () -> assertEquals(
                        List.of(),
                        events,
                        "Neither payment nor reservation should occur"
                )
        );
    }

    @Test
    @DisplayName("TC_OS_02 - Accepts an order when requested quantity equals available stock")
    void shouldAcceptOrderWithExactAvailableStock() {
        List<String> events = new ArrayList<>();

        Product product = product("P1", "10.00");
        FakeInventory inventory = new FakeInventory(
                Map.of("P1", 5),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 5))
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(0, inventory.available("P1")),
                () -> assertEquals(1, inventory.reservationCount("P1")),
                () -> assertEquals(5, inventory.reservedQuantity("P1")),
                () -> assertEquals(1, payment.calls)
        );
    }

    @Test
    @DisplayName("TC_OS_03 - Accepts an order when inventory exceeds requested quantity")
    void shouldAcceptOrderWithExcessInventory() {
        List<String> events = new ArrayList<>();

        Product product = product("P1", "10.00");
        FakeInventory inventory = new FakeInventory(
                Map.of("P1", 6),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 5))
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, inventory.available("P1")),
                () -> assertEquals(1, inventory.reservationCount("P1")),
                () -> assertEquals(5, inventory.reservedQuantity("P1")),
                () -> assertEquals(1, payment.calls)
        );
    }

    @Test
    @DisplayName("TC_OS_04 - Prevents partial reservations when one cart item is out of stock")
    void shouldNotReserveAnyItemsWhenOneItemIsOutOfStock() {
        List<String> events = new ArrayList<>();

        Product productA = product("A", "10.00");
        Product productB = product("B", "5.00");

        FakeInventory inventory = new FakeInventory(
                Map.of("A", 5, "B", 2),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(
                        new CartItem(productA, 2),
                        new CartItem(productB, 3)
                )
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.OUT_OF_STOCK, result.status()),
                () -> assertEquals(5, inventory.available("A")),
                () -> assertEquals(2, inventory.available("B")),
                () -> assertEquals(0, inventory.reservationCount("A")),
                () -> assertEquals(0, inventory.reservationCount("B")),
                () -> assertEquals(0, payment.calls),
                () -> assertEquals(List.of(), events)
        );
    }

    @Test
    @DisplayName("TC_OS_05 - Authorizes payment using the correct customer and quoted total")
    void shouldAuthorizeCorrectCustomerAndQuotedAmount() {
        List<String> events = new ArrayList<>();

        Product product = product("P1", "20.00");
        FakeInventory inventory = new FakeInventory(
                Map.of("P1", 5),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 1))
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(CUSTOMER_ID, payment.lastCustomerId),
                () -> assertEquals(money("32.76"), payment.lastAmount),
                () -> assertEquals(result.quote().total(), payment.lastAmount)
        );
    }

    @Test
    @DisplayName("TC_OS_06 - Leaves inventory unchanged when payment is declined")
    void shouldNotReserveInventoryWhenPaymentIsDeclined() {
        List<String> events = new ArrayList<>();

        Product product = product("P1", "20.00");
        FakeInventory inventory = new FakeInventory(
                Map.of("P1", 5),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(false, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 1))
        );

        assertAll(
                () -> assertEquals(
                        OrderResult.Status.PAYMENT_DECLINED,
                        result.status()
                ),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(5, inventory.available("P1")),
                () -> assertEquals(0, inventory.reservationCount("P1")),
                () -> assertEquals(
                        List.of("authorize"),
                        events,
                        "Payment must be attempted, but inventory must not be reserved"
                )
        );
    }

    @Test
    @DisplayName("TC_OS_07 - Authorizes payment before reserving each cart item")
    void shouldAuthorizePaymentBeforeReservingInventory() {
        List<String> events = new ArrayList<>();

        Product productA = product("A", "10.00");
        Product productB = product("B", "5.00");

        FakeInventory inventory = new FakeInventory(
                Map.of("A", 5, "B", 5),
                events
        );
        StubPaymentGateway payment = new StubPaymentGateway(true, events);

        OrderResult result = place(
                service(inventory, payment),
                List.of(
                        new CartItem(productA, 2),
                        new CartItem(productB, 3)
                )
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(
                        List.of("authorize", "reserve:A", "reserve:B"),
                        events,
                        "Authorization must happen before any inventory reservation"
                ),
                () -> assertEquals(1, inventory.reservationCount("A")),
                () -> assertEquals(1, inventory.reservationCount("B")),
                () -> assertEquals(2, inventory.reservedQuantity("A")),
                () -> assertEquals(3, inventory.reservedQuantity("B")),
                () -> assertEquals(3, inventory.available("A")),
                () -> assertEquals(2, inventory.available("B"))
        );
    }
}