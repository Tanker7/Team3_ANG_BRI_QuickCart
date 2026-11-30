package edu.testing.quickcart.infra;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Property-based tests for {@link InMemoryInventory}. */
class InMemoryInventoryPropertyTest {

    private static final String PRODUCT_ID = "P1";

    record Reservation(int initialStock, int quantity) {}

    // Property 1: a successful reservation lowers stock by exactly the reserved quantity and never below zero.
    // Matters because negative stock would let the shop sell items it does not have.
    // Initial stock starts at 1 because no positive quantity can be validly reserved from 0.
    @Property(tries = 100)
    void successfulReservationNeverMakesStockNegative(@ForAll("validReservations") Reservation r) {
        InMemoryInventory inventory = new InMemoryInventory(Map.of(PRODUCT_ID, r.initialStock()));

        inventory.reserve(PRODUCT_ID, r.quantity());

        int remaining = inventory.available(PRODUCT_ID);
        assertEquals(r.initialStock() - r.quantity(), remaining);
        assertTrue(remaining >= 0, "stock became negative: " + remaining);
    }

    // Property 2: asking for more than is available is rejected and leaves stock untouched.
    // Matters because a failed reservation must not partially consume inventory.
    @Property(tries = 100)
    void failedReservationPreservesInventory(@ForAll @IntRange(min = 0, max = 1_000) int initialStock,
                                             @ForAll @IntRange(min = 1, max = 1_000) int excess) {
        InMemoryInventory inventory = new InMemoryInventory(Map.of(PRODUCT_ID, initialStock));

        assertThrows(IllegalArgumentException.class, () -> inventory.reserve(PRODUCT_ID, initialStock + excess));

        assertEquals(initialStock, inventory.available(PRODUCT_ID));
    }

    @Provide
    Arbitrary<Reservation> validReservations() {
        return Arbitraries.integers().between(1, 1_000).flatMap(stock ->
                Arbitraries.integers().between(1, stock).map(quantity -> new Reservation(stock, quantity)));
    }
}
