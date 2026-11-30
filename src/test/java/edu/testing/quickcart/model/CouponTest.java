
package edu.testing.quickcart.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link Coupon}.
 *
 * Tests constructor validation for coupon codes, discount amounts,
 * and validity dates, including null, blank, negative, and valid values.
 */
class CouponTest {

    private static final LocalDate START_DATE = LocalDate.of(2026, 11, 1);
    private static final LocalDate END_DATE = LocalDate.of(2026, 11, 10);

    /**
     * Verifies that a null coupon code throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_C_01 - Rejects a null coupon code")
    void shouldRejectNullCode() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Coupon(null, new BigDecimal("5.00"), START_DATE, END_DATE)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that an empty coupon code throws an IllegalArgumentException
     * with the expected message.
     */
    @Test
    @DisplayName("TC_C_02 - Rejects an empty coupon code")
    void shouldRejectEmptyCode() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Coupon("", new BigDecimal("5.00"), START_DATE, END_DATE)
        );

        assertEquals("code must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a whitespace-only coupon code throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_C_03 - Rejects a whitespace-only coupon code")
    void shouldRejectWhitespaceCode() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Coupon("   ", new BigDecimal("5.00"), START_DATE, END_DATE)
        );

        assertEquals("code must be nonblank", exception.getMessage());
    }

    /**
     * Verifies that a null discount amount throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_C_04 - Rejects a null discount amount")
    void shouldRejectNullAmountOff() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Coupon("SAVE5", null, START_DATE, END_DATE)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that a negative discount amount throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_C_05 - Rejects a negative discount amount")
    void shouldRejectNegativeAmountOff() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Coupon("SAVE5", new BigDecimal("-0.01"), START_DATE, END_DATE)
        );

        assertEquals("amountOff must be nonnegative", exception.getMessage());
    }

    /**
     * Verifies that a zero discount amount is accepted.
     */
    @Test
    @DisplayName("TC_C_06 - Accepts a zero discount amount")
    void shouldAcceptZeroAmountOff() {
        Coupon coupon = new Coupon(
                "SAVE5",
                new BigDecimal("0.00"),
                START_DATE,
                END_DATE
        );

        assertNotNull(coupon);
        assertEquals(new BigDecimal("0.00"), coupon.amountOff());
    }

    /**
     * Verifies that a positive discount amount is accepted.
     */
    @Test
    @DisplayName("TC_C_07 - Accepts a positive discount amount")
    void shouldAcceptPositiveAmountOff() {
        Coupon coupon = new Coupon(
                "SAVE5",
                new BigDecimal("0.01"),
                START_DATE,
                END_DATE
        );

        assertNotNull(coupon);
        assertEquals(new BigDecimal("0.01"), coupon.amountOff());
    }

    /**
     * Verifies that a null start date throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_C_08 - Rejects a null start date")
    void shouldRejectNullStartDate() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Coupon("SAVE5", new BigDecimal("5.00"), null, END_DATE)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that a null end date throws a NullPointerException.
     */
    @Test
    @DisplayName("TC_C_09 - Rejects a null end date")
    void shouldRejectNullEndDate() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new Coupon("SAVE5", new BigDecimal("5.00"), START_DATE, null)
        );

        assertNull(exception.getMessage());
    }

    /**
     * Verifies that an end date before the start date throws an
     * IllegalArgumentException with the expected message.
     */
    @Test
    @DisplayName("TC_C_10 - Rejects an end date before the start date")
    void shouldRejectInvalidDateRange() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new Coupon(
                        "SAVE5",
                        new BigDecimal("5.00"),
                        END_DATE,
                        START_DATE
                )
        );

        assertEquals("endDate before startDate", exception.getMessage());
    }

    /**
     * Verifies that a coupon with identical start and end dates
     * is accepted.
     */
    @Test
    @DisplayName("TC_C_11 - Accepts identical start and end dates")
    void shouldAcceptSameStartAndEndDate() {
        Coupon coupon = new Coupon(
                "SAVE5",
                new BigDecimal("5.00"),
                START_DATE,
                START_DATE
        );

        assertNotNull(coupon);
        assertEquals(START_DATE, coupon.startDate());
        assertEquals(START_DATE, coupon.endDate());
    }

    /**
     * Verifies that a coupon with a normal validity period
     * is accepted.
     */
    @Test
    @DisplayName("TC_C_12 - Accepts a normal coupon validity period")
    void shouldAcceptNormalDateRange() {
        Coupon coupon = new Coupon(
                "SAVE5",
                new BigDecimal("5.00"),
                START_DATE,
                END_DATE
        );

        assertNotNull(coupon);
        assertEquals(START_DATE, coupon.startDate());
        assertEquals(END_DATE, coupon.endDate());
    }
}