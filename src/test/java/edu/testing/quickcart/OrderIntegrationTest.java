package edu.testing.quickcart;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import edu.testing.quickcart.infra.InMemoryInventory;
import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.Product;
import edu.testing.quickcart.service.OrderResult;
import edu.testing.quickcart.service.OrderService;
import edu.testing.quickcart.service.PaymentGateway;
import edu.testing.quickcart.service.PricingService;

/**
 * Integration tests: REAL OrderService + REAL PricingService + REAL InMemoryInventory.
 * Only PaymentGateway is replaced, by a hand-written stub.
 */
class OrderIntegrationTest {

    private static final String CUSTOMER_ID = "C1";
    private static final String PROVINCE = "ON";
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 9, 15);

    /** Hand-written PaymentGateway stub: fixed answer, call counter, and recorded arguments. */
    static class StubPaymentGateway implements PaymentGateway {
        private final boolean approve;
        int calls = 0;
        String lastCustomerId;
        BigDecimal lastAmount;

        StubPaymentGateway(boolean approve) {
            this.approve = approve;
        }

        @Override
        public boolean authorize(String customerId, BigDecimal amount) {
            calls++;
            lastCustomerId = customerId;
            lastAmount = amount;
            return approve;
        }
    }

    private static Product product(String id, String price) {
        return new Product(id, "Product " + id, new BigDecimal(price));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static OrderResult place(OrderService service, List<CartItem> items) {
        return service.placeOrder(CUSTOMER_ID, items, CustomerTier.STANDARD, null, PROVINCE, ORDER_DATE);
    }

    // 1. Successful order

    // Happy path across all collaborators: correct quote, payment authorized once for the
    // quoted total, and inventory reserved after approval.
    @Test
    @DisplayName("1. Successful order: correct quote, payment authorized for total, stock reserved")
    void successfulOrder() {
        Product p = product("P1", "20.00");
        InMemoryInventory inventory = new InMemoryInventory(Map.of("P1", 5));
        StubPaymentGateway payment = new StubPaymentGateway(true);
        OrderService service = new OrderService(new PricingService(), inventory, payment);

        assertEquals(5, inventory.available("P1"), "precondition: initial stock");

        OrderResult result = place(service, List.of(new CartItem(p, 1)));

        assertAll(
                () -> assertEquals(money("20.00"), result.quote().merchandise(), "merchandise"),
                () -> assertEquals(money("8.99"), result.quote().shipping(), "shipping"),
                () -> assertEquals(money("3.77"), result.quote().tax(), "tax"),
                () -> assertEquals(money("32.76"), result.quote().total(), "total"),
                () -> assertEquals(1, payment.calls, "authorize call count"),
                () -> assertEquals(CUSTOMER_ID, payment.lastCustomerId, "authorized customerId"),
                () -> assertEquals(money("32.76"), payment.lastAmount, "authorized amount"),
                () -> assertEquals(result.quote().total(), payment.lastAmount,
                        "authorized amount must equal quoted total"),
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status(), "status"),
                () -> assertEquals(4, inventory.available("P1"), "stock after order"));
    }

    // 2. Payment declined

    // Declined payment must leave inventory untouched (risk: reserving stock before authorization).
    @Test
    @DisplayName("2. Payment declined: status PAYMENT_DECLINED and stock unchanged")
    void paymentDeclined() {
        Product p = product("P1", "20.00");
        InMemoryInventory inventory = new InMemoryInventory(Map.of("P1", 5));
        StubPaymentGateway payment = new StubPaymentGateway(false);
        OrderService service = new OrderService(new PricingService(), inventory, payment);

        assertEquals(5, inventory.available("P1"), "precondition: initial stock");

        OrderResult result = place(service, List.of(new CartItem(p, 1)));

        assertAll(
                () -> assertEquals(OrderResult.Status.PAYMENT_DECLINED, result.status(), "status"),
                () -> assertEquals(1, payment.calls, "authorize call count"),
                () -> assertEquals(CUSTOMER_ID, payment.lastCustomerId, "authorized customerId"),
                () -> assertEquals(result.quote().total(), payment.lastAmount,
                        "authorized amount must equal quoted total"),
                () -> assertEquals(5, inventory.available("P1"), "stock after declined order"));
    }

    // 3. One item out of stock

    // Any out-of-stock line must stop the order before payment and before any inventory change
    // (risk: partial reservation of earlier lines, or charging the customer anyway).
    @Test
    @DisplayName("3. One item out of stock: OUT_OF_STOCK, no payment attempt, stock unchanged")
    void oneItemOutOfStock() {
        Product a = product("A", "10.00");
        Product b = product("B", "5.00");
        InMemoryInventory inventory = new InMemoryInventory(Map.of("A", 5, "B", 2));
        StubPaymentGateway payment = new StubPaymentGateway(true);
        OrderService service = new OrderService(new PricingService(), inventory, payment);

        assertAll("preconditions",
                () -> assertEquals(5, inventory.available("A")),
                () -> assertEquals(2, inventory.available("B")));

        OrderResult result = place(service, List.of(new CartItem(a, 2), new CartItem(b, 3)));

        assertAll(
                () -> assertEquals(OrderResult.Status.OUT_OF_STOCK, result.status(), "status"),
                () -> assertEquals(0, payment.calls, "authorize must never be called"),
                () -> assertEquals(5, inventory.available("A"), "stock A unchanged"),
                () -> assertEquals(2, inventory.available("B"), "stock B unchanged"));
    }

    // 4. Exact available stock

    // Ordering exactly the available quantity is valid (risk: off-by-one stock check, < vs <=).
    @Test
    @DisplayName("4. Ordering exactly the available stock is accepted and empties stock")
    void exactAvailableStock() {
        Product p = product("P1", "10.00");
        InMemoryInventory inventory = new InMemoryInventory(Map.of("P1", 5));
        StubPaymentGateway payment = new StubPaymentGateway(true);
        OrderService service = new OrderService(new PricingService(), inventory, payment);

        assertEquals(5, inventory.available("P1"), "precondition: initial stock");

        OrderResult result = place(service, List.of(new CartItem(p, 5)));

        assertAll(
                () -> assertEquals(OrderResult.Status.ACCEPTED, result.status(), "status"),
                () -> assertEquals(1, payment.calls, "authorize call count"),
                () -> assertEquals(result.quote().total(), payment.lastAmount,
                        "authorized amount must equal quoted total"),
                () -> assertEquals(0, inventory.available("P1"), "stock after order"));
    }
}