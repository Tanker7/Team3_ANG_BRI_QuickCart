
package edu.testing.quickcart.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link CartItem}.
 *
 * Tests null product validation, quantity validation,
 * and successful construction with valid inputs.
 */
class CartItemTest {

    /**
     * Verifies that constructing a CartItem with a null product
     * throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_CI_01 - Rejects a null product")
    void shouldRejectNullProduct() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new CartItem(null, 1)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that constructing a CartItem with a negative
     * quantity throws an IllegalArgumentException with the
     * expected message.
     */
    @Test
    @DisplayName("TC_CI_02 - Rejects a negative quantity")
    void shouldRejectNegativeQuantity() {
        Product product = new Product("P1", "Test Product", new BigDecimal("10.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CartItem(product, -1)
        );

        assertEquals("quantity must be positive", exception.getMessage());
    }

    /**
     * Verifies that constructing a CartItem with a quantity
     * of zero throws an IllegalArgumentException with the
     * expected message.
     */
    @Test
    @DisplayName("TC_CI_03 - Rejects a zero quantity")
    void shouldRejectZeroQuantity() {
        Product product = new Product("P1", "Test Product", new BigDecimal("10.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new CartItem(product, 0)
        );

        assertEquals("quantity must be positive", exception.getMessage());
    }

    /**
     * Verifies that a CartItem can be successfully constructed
     * with a valid product and the smallest valid quantity.
     */
    @Test
    @DisplayName("TC_CI_04 - Constructs successfully with quantity one")
    void shouldConstructWithValidProductAndQuantity() {
        Product product = new Product("P1", "Test Product", new BigDecimal("10.00"));

        CartItem cartItem = new CartItem(product, 1);

        assertNotNull(cartItem);
        assertSame(product, cartItem.product());
        assertEquals(1, cartItem.quantity());
    }
}