
package edu.testing.quickcart.infra;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link InMemoryInventory}.
 *
 * Tests stock allocation, product availability, successful
 * reservations, insufficient stock, invalid reservation quantities,
 * and multiple reservations.
 */
class InMemoryInventoryTest {

    /**
     * Verifies that the inventory correctly initializes stock
     * for multiple products.
     */
    @Test
    @DisplayName("TC_II_01 - Initializes inventory with multiple products")
    void shouldInitializeInventoryWithMultipleProducts() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5, "P2", 10)
        );

        assertEquals(5, inventory.available("P1"));
        assertEquals(10, inventory.available("P2"));
    }

    /**
     * Verifies that requesting the availability of an unknown
     * product returns zero.
     */
    @Test
    @DisplayName("TC_II_02 - Returns zero for an unknown product")
    void shouldReturnZeroForUnknownProduct() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        assertEquals(0, inventory.available("UNKNOWN"));
    }

    /**
     * Verifies that a successful reservation decreases the
     * available stock by the requested quantity.
     */
    @Test
    @DisplayName("TC_II_03 - Decreases stock after a successful reservation")
    void shouldDecreaseStockAfterReservation() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 10)
        );

        inventory.reserve("P1", 3);

        assertEquals(7, inventory.available("P1"));
    }

    /**
     * Verifies that reserving exactly the available stock
     * is permitted and leaves zero stock remaining.
     */
    @Test
    @DisplayName("TC_II_04 - Allows reservation of exact available stock")
    void shouldAllowReservationOfExactAvailableStock() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        inventory.reserve("P1", 5);

        assertEquals(0, inventory.available("P1"));
    }

    /**
     * Verifies that a reservation exceeding available stock
     * throws an exception with the expected message and
     * does not change the inventory.
     */
    @Test
    @DisplayName("TC_II_05 - Rejects reservations exceeding available stock")
    void shouldRejectReservationExceedingAvailableStock() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 4)
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> inventory.reserve("P1", 5)
        );

        assertEquals("cannot reserve", exception.getMessage());
        assertEquals(4, inventory.available("P1"));
    }

    /**
     * Verifies that a reservation quantity of zero is rejected
     * with the expected message and without changing the inventory.
     */
    @Test
    @DisplayName("TC_II_06 - Rejects a reservation quantity of zero")
    void shouldRejectZeroReservationQuantity() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> inventory.reserve("P1", 0)
        );

        assertEquals("cannot reserve", exception.getMessage());
        assertEquals(5, inventory.available("P1"));
    }

    /**
     * Verifies that a negative reservation quantity is rejected
     * with the expected message and without changing the inventory.
     */
    @Test
    @DisplayName("TC_II_07 - Rejects a negative reservation quantity")
    void shouldRejectNegativeReservationQuantity() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 5)
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> inventory.reserve("P1", -1)
        );

        assertEquals("cannot reserve", exception.getMessage());
        assertEquals(5, inventory.available("P1"));
    }

    /**
     * Verifies that multiple successful reservations are applied
     * sequentially and that availability reflects each reservation.
     */
    @Test
    @DisplayName("TC_II_08 - Applies sequential reservations correctly")
    void shouldApplySequentialReservationsCorrectly() {
        InMemoryInventory inventory = new InMemoryInventory(
                Map.of("P1", 10)
        );

        inventory.reserve("P1", 3);
        assertEquals(7, inventory.available("P1"));

        inventory.reserve("P1", 4);
        assertEquals(3, inventory.available("P1"));
    }
}