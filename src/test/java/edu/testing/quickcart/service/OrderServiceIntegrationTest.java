package edu.testing.quickcart.service;

import edu.testing.quickcart.infra.InMemoryInventory;
import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.Coupon;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests for {@link OrderService}.
 *
 * These tests use the real OrderService, PricingService, and
 * InMemoryInventory implementation. Only PaymentGateway is replaced
 * with a hand-written stub.
 *
 * The tests verify that pricing, payment authorization, and inventory
 * management work together correctly during order placement.
 *
 * Test cases follow the OrderServiceIntegrationTest table in the
 * testing strategy.
 */
class OrderServiceIntegrationTest {

    private static final String CUSTOMER_ID = "C1";
    private static final String PROVINCE = "ON";

    private static final LocalDate ORDER_DATE =
            LocalDate.of(2026, 9, 15);

    /**
     * Hand-written payment stub that returns a predetermined result
     * and records authorization calls and arguments.
     */
    private static class StubPaymentGateway implements PaymentGateway {

        private final boolean approve;

        private int calls;
        private String lastCustomerId;
        private BigDecimal lastAmount;

        /**
         * Creates a payment stub with the specified authorization result.
         *
         * @param approve whether payment should be approved
         */
        StubPaymentGateway(boolean approve) {
            this.approve = approve;
        }

        /** Records the authorization request and returns the configured result. */
        @Override
        public boolean authorize(String customerId, BigDecimal amount) {
            calls++;
            lastCustomerId = customerId;
            lastAmount = amount;

            return approve;
        }
    }

    /** Creates a product with the specified ID and unit price. */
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

    /** Creates a coupon active on the standard integration test date. */
    private static Coupon activeCoupon(String amountOff) {
        return new Coupon(
                "SAVE",
                money(amountOff),
                ORDER_DATE.minusDays(10),
                ORDER_DATE.plusDays(10)
        );
    }

    /** Creates an order service using the real pricing and inventory services. */
    private static OrderService service(
            InMemoryInventory inventory,
            StubPaymentGateway payment
    ) {
        return new OrderService(
                new PricingService(),
                inventory,
                payment
        );
    }

    /** Places an order using the supplied tier, coupon, and cart items. */
    private static OrderResult place(
            OrderService service,
            List<CartItem> items,
            CustomerTier tier,
            Coupon coupon
    ) {
        return service.placeOrder(
                CUSTOMER_ID,
                items,
                tier,
                coupon,
                PROVINCE,
                ORDER_DATE
        );
    }

    @Test
    @DisplayName("TC_OSI_01 - Processes a successful order across all services")
    void shouldCompleteSuccessfulOrder() {
        Product product = product("P1", "20.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        StubPaymentGateway payment = new StubPaymentGateway(true);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 1)),
                CustomerTier.STANDARD,
                null
        );

        assertAll(
                () -> assertEquals(money("20.00"), result.quote().merchandise()),
                () -> assertEquals(money("8.99"), result.quote().shipping()),
                () -> assertEquals(money("3.77"), result.quote().tax()),
                () -> assertEquals(money("32.76"), result.quote().total()),
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(CUSTOMER_ID, payment.lastCustomerId),
                () -> assertEquals(money("32.76"), payment.lastAmount),
                () -> assertEquals(result.quote().total(), payment.lastAmount),
                () -> assertEquals(4, inventory.available("P1"))
        );
    }

    @Test
    @DisplayName("TC_OSI_02 - Leaves inventory unchanged when payment is declined")
    void shouldLeaveInventoryUnchangedWhenPaymentIsDeclined() {
        Product product = product("P1", "20.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        StubPaymentGateway payment = new StubPaymentGateway(false);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 1)),
                CustomerTier.STANDARD,
                null
        );

        assertAll(
                () -> assertEquals(
                        OrderResult.Status.PAYMENT_DECLINED,
                        result.status()
                ),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(CUSTOMER_ID, payment.lastCustomerId),
                () -> assertEquals(money("32.76"), payment.lastAmount),
                () -> assertEquals(5, inventory.available("P1"))
        );
    }

    @Test
    @DisplayName("TC_OSI_03 - Prevents partial inventory changes when an item is out of stock")
    void shouldRejectOrderWhenOneItemIsOutOfStock() {
        Product productA = product("A", "10.00");
        Product productB = product("B", "5.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("A", 5, "B", 2)
        );

        StubPaymentGateway payment = new StubPaymentGateway(true);

        OrderResult result = place(
                service(inventory, payment),
                List.of(
                        new CartItem(productA, 2),
                        new CartItem(productB, 3)
                ),
                CustomerTier.STANDARD,
                null
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.OUT_OF_STOCK, result.status()),
                () -> assertEquals(0, payment.calls),
                () -> assertEquals(5, inventory.available("A")),
                () -> assertEquals(2, inventory.available("B"))
        );
    }

    @Test
    @DisplayName("TC_OSI_04 - Accepts an order using exactly the available stock")
    void shouldAcceptOrderWithExactAvailableStock() {
        Product product = product("P1", "10.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        StubPaymentGateway payment = new StubPaymentGateway(true);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 5)),
                CustomerTier.STANDARD,
                null
        );

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(result.quote().total(), payment.lastAmount),
                () -> assertEquals(0, inventory.available("P1"))
        );
    }

    @Test
    @DisplayName("TC_OSI_05 - Integrates multiple-item pricing and inventory reservation")
    void shouldProcessMultipleItemsWithCorrectPricingAndInventory() {
        Product productA = product("A", "10.00");
        Product productB = product("B", "5.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("A", 5, "B", 5)
        );

        StubPaymentGateway payment = new StubPaymentGateway(true);

        OrderResult result = place(
                service(inventory, payment),
                List.of(
                        new CartItem(productA, 2),
                        new CartItem(productB, 3)
                ),
                CustomerTier.STANDARD,
                null
        );

        assertAll(
                () -> assertEquals(money("35.00"), result.quote().merchandise()),
                () -> assertEquals(money("8.99"), result.quote().shipping()),
                () -> assertEquals(money("5.72"), result.quote().tax()),
                () -> assertEquals(money("49.71"), result.quote().total()),
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(result.quote().total(), payment.lastAmount),
                () -> assertEquals(3, inventory.available("A")),
                () -> assertEquals(2, inventory.available("B"))
        );
    }

    @Test
    @DisplayName("TC_OSI_06 - Integrates bulk, GOLD, coupon, shipping, tax, payment, and inventory")
    void shouldProcessOrderWithCombinedDiscountsAndInventory() {
        Product product = product("P1", "10.00");

        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 15)
        );

        StubPaymentGateway payment = new StubPaymentGateway(true);

        OrderResult result = place(
                service(inventory, payment),
                List.of(new CartItem(product, 10)),
                CustomerTier.GOLD,
                activeCoupon("5.00")
        );

        assertAll(
                () -> assertEquals(money("80.50"), result.quote().merchandise()),
                () -> assertEquals(money("8.99"), result.quote().shipping()),
                () -> assertEquals(money("11.63"), result.quote().tax()),
                () -> assertEquals(money("101.12"), result.quote().total()),
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status()),
                () -> assertEquals(1, payment.calls),
                () -> assertEquals(money("101.12"), payment.lastAmount),
                () -> assertEquals(5, inventory.available("P1"))
        );
    }
}