
package edu.testing.quickcart.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link Product}.
 *
 * Tests constructor validation for product IDs, names, and unit prices,
 * including null, blank, whitespace-only, negative, and valid values.
 */
class ProductTest {

    /**
     * Verifies that a null product ID throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_P_01 - Rejects a null product ID")
    void shouldRejectNullId() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Product(null, "Test Product", new BigDecimal("10.00"))
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that an empty product ID throws an IllegalArgumentException
     * with the expected message.
     */
    @Test
    @DisplayName("TC_P_02 - Rejects an empty product ID")
    void shouldRejectEmptyId() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Product("", "Test Product", new BigDecimal("10.00"))
        );

        assertEquals("id/name must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a whitespace-only product ID throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_P_03 - Rejects a whitespace-only product ID")
    void shouldRejectWhitespaceId() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Product("   ", "Test Product", new BigDecimal("10.00"))
        );

        assertEquals("id/name must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a null product name throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_P_04 - Rejects a null product name")
    void shouldRejectNullName() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Product("P1", null, new BigDecimal("10.00"))
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that an empty product name throws an IllegalArgumentException
     * with the expected message.
     */
    @Test
    @DisplayName("TC_P_05 - Rejects an empty product name")
    void shouldRejectEmptyName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Product("P1", "", new BigDecimal("10.00"))
        );

        assertEquals("id/name must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a whitespace-only product name throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_P_06 - Rejects a whitespace-only product name")
    void shouldRejectWhitespaceName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Product("P1", "   ", new BigDecimal("10.00"))
        );

        assertEquals("id/name must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a null unit price throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_P_07 - Rejects a null unit price")
    void shouldRejectNullUnitPrice() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Product("P1", "Test Product", null)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that a negative unit price throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_P_08 - Rejects a negative unit price")
    void shouldRejectNegativeUnitPrice() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Product("P1", "Test Product", new BigDecimal("-0.01"))
        );

        assertEquals("price must be nonnegative", exception.getMessage());
    }

    /**
     * Verifies that a unit price of zero is accepted.
     */
    @Test
    @DisplayName("TC_P_09 - Accepts a zero unit price")
    void shouldAcceptZeroUnitPrice() {
        Product product = new Product(
                "P1",
                "Test Product",
                new BigDecimal("0.00")
        );

        assertNotNull(product);
        assertEquals(new BigDecimal("0.00"), product.unitPrice());
    }

    /**
     * Verifies that a positive unit price is accepted.
     */
    @Test
    @DisplayName("TC_P_10 - Accepts a positive unit price")
    void shouldAcceptPositiveUnitPrice() {
        Product product = new Product(
                "P1",
                "Test Product",
                new BigDecimal("0.01")
        );

        assertNotNull(product);
        assertEquals(new BigDecimal("0.01"), product.unitPrice());
    }
}