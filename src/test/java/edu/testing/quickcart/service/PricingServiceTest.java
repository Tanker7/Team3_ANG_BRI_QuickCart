package edu.testing.quickcart.service;

import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.Coupon;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.OrderQuote;
import edu.testing.quickcart.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link PricingService}.
 *<p>
 * Tests merchandise calculations, bulk discounts, GOLD discounts,
 * coupon eligibility, shipping thresholds, provincial taxes,
 * rounding, and complete order quote calculations.
 *<p>
 * Test cases follow the PricingServiceTest table in the testing strategy.
 */
class PricingServiceTest {

    private static final LocalDate ORDER_DATE =
            LocalDate.of(2026, 9, 15);

    private final PricingService pricing = new PricingService();

    /** Creates a product with the specified ID and unit price. */
    private static Product product(String id, String price) {
        return new Product(id, "Product " + id, money(price));
    }

    /** Creates a single-item cart with the specified price and quantity. */
    private static List<CartItem> cart(String price, int quantity) {
        return List.of(new CartItem(product("P1", price), quantity));
    }

    /** Creates a coupon active on the standard test order date. */
    private static Coupon activeCoupon(String amountOff) {
        return new Coupon(
                "SAVE",
                money(amountOff),
                ORDER_DATE.minusDays(10),
                ORDER_DATE.plusDays(10)
        );
    }

    /** Converts a string into a {@link BigDecimal}. */
    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    /** Generates a quote using the standard test order date. */
    private OrderQuote quote(
            List<CartItem> items,
            CustomerTier tier,
            Coupon coupon,
            String province
    ) {
        return pricing.quote(items, tier, coupon, province, ORDER_DATE);
    }

    @Test
    @DisplayName("TC_PS_01 - Calculates merchandise for one product")
    void shouldCalculateBasicLineSubtotal() {
        OrderQuote quote = quote(
                cart("10.00", 2), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money("20.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_02 - Calculates merchandise for multiple products")
    void shouldCalculateMultipleCartItems() {
        List<CartItem> items = List.of(
                new CartItem(product("A", "10.00"), 2),
                new CartItem(product("B", "5.00"), 3)
        );

        OrderQuote quote = quote(items, CustomerTier.STANDARD, null, "ON");

        assertEquals(money("35.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_03 - Rejects an empty cart")
    void shouldRejectEmptyCart() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> quote(List.of(), CustomerTier.STANDARD, null, "ON")
        );

        assertEquals("cart must not be empty", exception.getMessage());
    }

    @Test
    @DisplayName("TC_PS_04 - Calculates merchandise for a zero-price product")
    void shouldAcceptZeroPriceProduct() {
        OrderQuote quote = quote(
                cart("0.00", 1), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money("0.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_05 - Calculates merchandise for a positive-price product")
    void shouldAcceptPositivePriceProduct() {
        OrderQuote quote = quote(
                cart("0.01", 1), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money("0.01"), quote.merchandise());
    }

    @ParameterizedTest(name = "Quantity {0} produces merchandise {1}")
    @DisplayName("TC_PS_06-08 - Applies bulk discount at the quantity boundary")
    @CsvSource({
            "9, 90.00",
            "10, 95.00",
            "11, 104.50"
    })
    void shouldApplyBulkDiscountAtCorrectQuantity(
            int quantity,
            String expectedMerchandise
    ) {
        OrderQuote quote = quote(
                cart("10.00", quantity), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money(expectedMerchandise), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_09 - Applies bulk discounts independently per cart line")
    void shouldApplyBulkDiscountPerLine() {
        Product product = product("P1", "10.00");

        OrderQuote quote = quote(
                List.of(
                        new CartItem(product, 5),
                        new CartItem(product, 5)
                ),
                CustomerTier.STANDARD,
                null,
                "ON"
        );

        assertEquals(money("100.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_10 - Compares bulk discounts across separate cart lines")
    void shouldDistinguishCombinedAndSeparateQuantities() {
        Product product = product("P1", "10.00");

        OrderQuote singleLine = quote(
                List.of(new CartItem(product, 10)),
                CustomerTier.STANDARD, null, "ON"
        );

        OrderQuote separateLines = quote(
                List.of(
                        new CartItem(product, 5),
                        new CartItem(product, 5)
                ),
                CustomerTier.STANDARD, null, "ON"
        );

        assertAll(
                () -> assertEquals(money("95.00"), singleLine.merchandise()),
                () -> assertEquals(money("100.00"), separateLines.merchandise())
        );
    }

    @Test
    @DisplayName("TC_PS_11 - STANDARD customers do not receive a GOLD discount")
    void shouldNotDiscountStandardCustomer() {
        OrderQuote quote = quote(
                cart("40.00", 1), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money("40.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_12 - Applies the GOLD customer discount")
    void shouldApplyGoldDiscount() {
        OrderQuote quote = quote(
                cart("40.00", 1), CustomerTier.GOLD, null, "ON"
        );

        assertEquals(money("36.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_13 - Applies bulk discount before GOLD discount")
    void shouldApplyBulkBeforeGoldDiscount() {
        OrderQuote quote = quote(
                cart("10.00", 10), CustomerTier.GOLD, null, "ON"
        );

        assertEquals(money("85.50"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_14 - Applies GOLD discount without bulk discount")
    void shouldApplyGoldDiscountWithoutBulkDiscount() {
        OrderQuote quote = quote(
                cart("10.00", 9), CustomerTier.GOLD, null, "ON"
        );

        assertEquals(money("81.00"), quote.merchandise());
    }

    @ParameterizedTest(name = "Merchandise {0} produces {1}")
    @DisplayName("TC_PS_15-17 - Tests the coupon eligibility boundary")
    @CsvSource({
            "49.99, 49.99",
            "50.00, 45.00",
            "50.01, 45.01"
    })
    void shouldApplyCouponAtCorrectMerchandiseThreshold(
            String merchandise,
            String expectedMerchandise
    ) {
        OrderQuote quote = quote(
                cart(merchandise, 1),
                CustomerTier.STANDARD,
                activeCoupon("5.00"),
                "ON"
        );

        assertEquals(money(expectedMerchandise), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_18 - Applies an eligible coupon")
    void shouldApplyEligibleCoupon() {
        OrderQuote quote = quote(
                cart("60.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("5.00"),
                "ON"
        );

        assertEquals(money("55.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_19 - Clamps merchandise to zero when coupon equals merchandise")
    void shouldAllowCouponEqualToMerchandise() {
        OrderQuote quote = quote(
                cart("60.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("60.00"),
                "ON"
        );

        assertEquals(money("0.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_20 - Prevents negative merchandise when coupon exceeds merchandise")
    void shouldPreventNegativeMerchandise() {
        OrderQuote quote = quote(
                cart("60.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("70.00"),
                "ON"
        );

        assertEquals(money("0.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_21 - Does not apply an inactive coupon")
    void shouldNotApplyInactiveCoupon() {
        Coupon coupon = new Coupon(
                "SAVE",
                money("5.00"),
                ORDER_DATE.plusDays(1),
                ORDER_DATE.plusDays(10)
        );

        OrderQuote quote = quote(
                cart("60.00", 1), CustomerTier.STANDARD, coupon, "ON"
        );

        assertEquals(money("60.00"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_22 - Calculates merchandise without a coupon")
    void shouldCalculateMerchandiseWithoutCoupon() {
        OrderQuote quote = quote(
                cart("60.00", 1), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money("60.00"), quote.merchandise());
    }

    @ParameterizedTest(name = "Order date {0} produces merchandise {1}")
    @DisplayName("TC_PS_23-27 - Tests coupon date boundaries")
    @CsvSource({
            "2026-10-31, 60.00",
            "2026-11-01, 55.00",
            "2026-11-05, 55.00",
            "2026-11-10, 55.00",
            "2026-11-11, 60.00"
    })
    void shouldApplyCouponOnlyWithinValidityDates(
            String orderDate,
            String expectedMerchandise
    ) {
        Coupon coupon = new Coupon(
                "NOV5",
                money("5.00"),
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 10)
        );

        OrderQuote quote = pricing.quote(
                cart("60.00", 1),
                CustomerTier.STANDARD,
                coupon,
                "ON",
                LocalDate.parse(orderDate)
        );

        assertEquals(money(expectedMerchandise), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_28 - Applies bulk, GOLD, and coupon discounts in order")
    void shouldApplyDiscountsInCorrectOrder() {
        OrderQuote quote = quote(
                cart("10.00", 10),
                CustomerTier.GOLD,
                activeCoupon("5.00"),
                "ON"
        );

        assertEquals(money("80.50"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_29 - GOLD discount can make a coupon ineligible")
    void shouldCheckCouponEligibilityAfterGoldDiscount() {
        OrderQuote quote = quote(
                cart("55.00", 1),
                CustomerTier.GOLD,
                activeCoupon("5.00"),
                "ON"
        );

        assertEquals(money("49.50"), quote.merchandise());
    }

    @Test
    @DisplayName("TC_PS_30 - Evaluates shipping after coupon discounts")
    void shouldEvaluateShippingAfterCouponDiscount() {
        OrderQuote quote = quote(
                cart("105.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("10.00"),
                "ON"
        );

        assertAll(
                () -> assertEquals(money("95.00"), quote.merchandise()),
                () -> assertEquals(money("8.99"), quote.shipping())
        );
    }

    @Test
    @DisplayName("TC_PS_31 - Evaluates shipping after GOLD discount")
    void shouldEvaluateShippingAfterGoldDiscount() {
        OrderQuote quote = quote(
                cart("120.00", 1), CustomerTier.GOLD, null, "ON"
        );

        assertAll(
                () -> assertEquals(money("108.00"), quote.merchandise()),
                () -> assertEquals(money("0.00"), quote.shipping())
        );
    }

    @Test
    @DisplayName("TC_PS_32 - Charges shipping when coupon reduces merchandise to zero")
    void shouldChargeShippingWhenMerchandiseIsZero() {
        OrderQuote quote = quote(
                cart("60.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("70.00"),
                "ON"
        );

        assertAll(
                () -> assertEquals(money("0.00"), quote.merchandise()),
                () -> assertEquals(money("8.99"), quote.shipping())
        );
    }

    @ParameterizedTest(name = "Merchandise {0} produces shipping {1}")
    @DisplayName("TC_PS_33-35 - Tests the free-shipping boundary")
    @CsvSource({
            "99.99, 8.99",
            "100.00, 0.00",
            "100.01, 0.00"
    })
    void shouldApplyFreeShippingAtCorrectThreshold(
            String merchandise,
            String expectedShipping
    ) {
        OrderQuote quote = quote(
                cart(merchandise, 1), CustomerTier.STANDARD, null, "ON"
        );

        assertEquals(money(expectedShipping), quote.shipping());
    }

    @ParameterizedTest(name = "Province {0} produces tax {1}")
    @DisplayName("TC_PS_36-38 - Calculates provincial tax including shipping")
    @CsvSource({
            "ON, 2.47",
            "BC, 2.28",
            "AB, 0.95"
    })
    void shouldCalculateProvincialTaxIncludingShipping(
            String province,
            String expectedTax
    ) {
        OrderQuote quote = quote(
                cart("10.00", 1), CustomerTier.STANDARD, null, province
        );

        assertAll(
                () -> assertEquals(money("8.99"), quote.shipping()),
                () -> assertEquals(money(expectedTax), quote.tax())
        );
    }

    @Test
    @DisplayName("TC_PS_39 - Rounds tax using HALF_UP")
    void shouldRoundTaxHalfUp() {
        OrderQuote quote = quote(
                cart("11.11", 1), CustomerTier.STANDARD, null, "AB"
        );

        assertEquals(money("1.01"), quote.tax());
    }

    @Test
    @DisplayName("TC_PS_40 - Calculates the complete order quote")
    void shouldCalculateCompleteOrderQuote() {
        OrderQuote quote = quote(
                cart("20.00", 1), CustomerTier.STANDARD, null, "ON"
        );

        assertAll(
                () -> assertEquals(money("20.00"), quote.merchandise()),
                () -> assertEquals(money("8.99"), quote.shipping()),
                () -> assertEquals(money("3.77"), quote.tax()),
                () -> assertEquals(money("32.76"), quote.total())
        );
    }

    @Test
    @DisplayName("TC_PS_41 - Calculates coupon, shipping, tax, and total together")
    void shouldCalculateCombinedCouponShippingAndTax() {
        OrderQuote quote = quote(
                cart("105.00", 1),
                CustomerTier.STANDARD,
                activeCoupon("10.00"),
                "ON"
        );

        assertAll(
                () -> assertEquals(money("95.00"), quote.merchandise()),
                () -> assertEquals(money("8.99"), quote.shipping()),
                () -> assertEquals(money("13.52"), quote.tax()),
                () -> assertEquals(money("117.51"), quote.total())
        );
    }

    @Test
    @DisplayName("TC_PS_42 - Rejects an unsupported province")
    void shouldRejectUnsupportedProvince() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> quote(
                        cart("20.00", 1),
                        CustomerTier.STANDARD,
                        null,
                        "QC"
                )
        );

        assertEquals("unsupported province: QC", exception.getMessage());
    }
}