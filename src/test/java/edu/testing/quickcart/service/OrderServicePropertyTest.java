package edu.testing.quickcart.service;

import edu.testing.quickcart.infra.InMemoryInventory;
import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.Product;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tuple;
import net.jqwik.api.statistics.Statistics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Property-based tests for {@link OrderService} using the real PricingService and
 * InMemoryInventory, with a payment stub that always declines.
 */
class OrderServicePropertyTest {

    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 9, 15);

    /** A cart line plus the stock held beyond the requested quantity (0 means exactly sufficient). */
    record StockedLine(BigDecimal unitPrice, int quantity, int extraStock) {}

    // Property 1: when payment is declined, the order is reported as declined and no stock is consumed.
    // Matters because a customer who was not charged must not have items taken out of inventory.
    @Property(tries = 100)
    void declinedPaymentNeverChangesInventory(@ForAll("stockedCarts") List<StockedLine> lines) {
        List<CartItem> items = new ArrayList<>();
        Map<String, Integer> initialStock = new HashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            StockedLine line = lines.get(i);
            String id = "P" + (i + 1);
            items.add(new CartItem(new Product(id, "Product " + id, line.unitPrice()), line.quantity()));
            initialStock.put(id, line.quantity() + line.extraStock());
        }
        boolean anyExact = lines.stream().anyMatch(line -> line.extraStock() == 0);
        Statistics.label("stock").collect(anyExact ? "some line exactly sufficient" : "all lines in excess");

        InMemoryInventory inventory = new InMemoryInventory(initialStock);
        PaymentGateway decliningPayment = (customerId, amount) -> false;
        OrderService orders = new OrderService(new PricingService(), inventory, decliningPayment);

        OrderResult result = orders.placeOrder("C1", items, CustomerTier.STANDARD, null, "ON", ORDER_DATE);

        assertEquals(OrderResult.Status.PAYMENT_DECLINED, result.status(), "status for stock " + initialStock);
        initialStock.forEach((id, stock) ->
                assertEquals(stock, inventory.available(id), "stock of " + id + " after declined payment"));
    }

    @Provide
    Arbitrary<List<StockedLine>> stockedCarts() {
        Arbitrary<Integer> extraStock = Arbitraries.frequencyOf(
                Tuple.of(1, Arbitraries.just(0)),
                Tuple.of(2, Arbitraries.integers().between(1, 20)));
        return Combinators.combine(
                        Arbitraries.integers().between(1, 20_000).map(cents -> BigDecimal.valueOf(cents, 2)),
                        Arbitraries.integers().between(1, 20),
                        extraStock)
                .as(StockedLine::new)
                .list().ofMinSize(1).ofMaxSize(4);
    }
}
