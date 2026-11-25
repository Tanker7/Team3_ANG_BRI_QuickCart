package edu.testing.quickcart;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.Coupon;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.OrderQuote;
import edu.testing.quickcart.model.Product;
import edu.testing.quickcart.service.PricingService;

/**
 * Pricing tests derived from PROJECT_SPECIFICATION.md.
 * Some tests are expected to FAIL against the current implementation because they expose defects.
 */
class PricingCouponShippingTaxTest {

    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 9, 15);

    private final PricingService pricing = new PricingService();

    // helpers

    private static Product product(String price) {
        return new Product("P1", "Widget", new BigDecimal(price));
    }

    private static List<CartItem> cart(String price, int qty) {
        return List.of(new CartItem(product(price), qty));
    }

    /** Coupon whose validity period strictly contains ORDER_DATE. */
    private static Coupon activeCoupon(String amountOff) {
        return new Coupon("SAVE", new BigDecimal(amountOff),
                ORDER_DATE.minusDays(10), ORDER_DATE.plusDays(10));
    }

    private OrderQuote quote(List<CartItem> items, CustomerTier tier, Coupon coupon, String province) {
        return pricing.quote(items, tier, coupon, province, ORDER_DATE);
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    // 1. Coupon $50 minimum

    // Boundary of the coupon minimum: coupon applies at exactly $50.00 and above, not below.
    @ParameterizedTest(name = "merchandise {0} -> {1}")
    @DisplayName("1. Coupon requires discounted merchandise of at least $50.00")
    @CsvSource({
            "49.99, 49.99",
            "50.00, 45.00",
            "50.01, 45.01"
    })
    void couponMinimumBoundary(String price, String expectedMerchandise) {
        OrderQuote q = quote(cart(price, 1), CustomerTier.STANDARD, activeCoupon("5.00"), "ON");
        assertEquals(money(expectedMerchandise), q.merchandise());
    }

    // 2. Coupon date inclusivity

    // Coupon validity must include both start and end dates.
    @ParameterizedTest(name = "order date {0} -> {1}")
    @DisplayName("2. Coupon validity includes both start and end dates")
    @CsvSource({
            "2026-10-31, 60.00",
            "2026-11-01, 55.00",
            "2026-11-05, 55.00",
            "2026-11-10, 55.00",
            "2026-11-11, 60.00"
    })
    void couponDateInclusivity(String orderDate, String expectedMerchandise) {
        Coupon coupon = new Coupon("NOV5", money("5.00"),
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10));
        OrderQuote q = pricing.quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, "ON",
                LocalDate.parse(orderDate));
        assertEquals(money(expectedMerchandise), q.merchandise());
    }

    // 3. Merchandise never negative

    // A coupon larger than the merchandise must clamp merchandise at zero, not go negative.
    @Test
    @DisplayName("3. Coupon larger than merchandise clamps merchandise to $0.00")
    void merchandiseNeverNegative() {
        OrderQuote q = quote(cart("60.00", 1), CustomerTier.STANDARD, activeCoupon("70.00"), "ON");
        assertEquals(money("0.00"), q.merchandise());
    }

    // 4. Discount order

    // Discounts must be applied in order bulk -> GOLD -> coupon; also hits the bulk qty=10 boundary.
    @Test
    @DisplayName("4. Discounts apply in order: bulk, then GOLD, then coupon")
    void discountOrderBulkGoldCoupon() {
        OrderQuote q = quote(cart("10.00", 10), CustomerTier.GOLD, activeCoupon("5.00"), "ON");
        // $100 x 0.95 = $95.00; x 0.90 = $85.50; - $5 = $80.50
        assertEquals(money("80.50"), q.merchandise());
    }

    // 5. GOLD removes coupon eligibility

    // Coupon minimum is checked AFTER the GOLD discount, so GOLD can push the order below $50.
    @Test
    @DisplayName("5. GOLD discount dropping merchandise below $50 makes coupon ineligible")
    void goldRemovesCouponEligibility() {
        OrderQuote q = quote(cart("55.00", 1), CustomerTier.GOLD, activeCoupon("5.00"), "ON");
        // $55 x 0.90 = $49.50 < $50 -> coupon not applied
        assertEquals(money("49.50"), q.merchandise());
    }

    // 6. Free shipping threshold

    // Free shipping boundary: $100.00 or more ships free (>= vs > risk).
    @ParameterizedTest(name = "merchandise {0} -> shipping {1}")
    @DisplayName("6. Shipping is free when merchandise is $100.00 or more")
    @CsvSource({
            "99.99,  8.99",
            "100.00, 0.00",
            "100.01, 0.00"
    })
    void freeShippingThreshold(String price, String expectedShipping) {
        OrderQuote q = quote(cart(price, 1), CustomerTier.STANDARD, null, "ON");
        assertEquals(money(expectedShipping), q.shipping());
    }

    // 7. Shipping uses discounted merchandise

    // Shipping threshold must use merchandise AFTER the coupon, not the raw subtotal.
    @Test
    @DisplayName("7. Shipping threshold is evaluated on discounted merchandise")
    void shippingUsesDiscountedMerchandise() {
        OrderQuote q = quote(cart("105.00", 1), CustomerTier.STANDARD, activeCoupon("10.00"), "ON");
        assertAll(
                () -> assertEquals(money("95.00"), q.merchandise(), "merchandise"),
                () -> assertEquals(money("8.99"), q.shipping(), "shipping"));
    }

    // 8. Tax by province, base includes shipping

    // Each province's rate must be applied to merchandise + shipping (tax-base risk).
    @ParameterizedTest(name = "{0} -> tax {1}")
    @DisplayName("8. Tax uses province rate on merchandise plus shipping")
    @CsvSource({
            "ON, 2.47",
            "BC, 2.28",
            "AB, 0.95"
    })
    void taxByProvinceIncludesShipping(String province, String expectedTax) {
        OrderQuote q = quote(cart("10.00", 1), CustomerTier.STANDARD, null, province);
        assertAll(
                () -> assertEquals(money("8.99"), q.shipping(), "shipping"),
                () -> assertEquals(money(expectedTax), q.tax(), "tax"));
    }

    // 9. Tax HALF_UP rounding

    // Tax of exactly half a cent must round up (HALF_UP, not HALF_EVEN / truncation).
    @Test
    @DisplayName("9. Tax rounds HALF_UP to two decimals ($1.005 -> $1.01)")
    void taxRoundsHalfUp() {
        OrderQuote q = quote(cart("11.11", 1), CustomerTier.STANDARD, null, "AB");
        // taxable = 11.11 + 8.99 = 20.10; 20.10 x 0.05 = 1.005 -> 1.01
        assertEquals(money("1.01"), q.tax());
    }

    // 10. Total composition

    // Total must equal merchandise + shipping + tax, with every component correct.
    @Test
    @DisplayName("10. Total = merchandise + shipping + tax")
    void totalComposition() {
        OrderQuote q = quote(cart("20.00", 1), CustomerTier.STANDARD, null, "ON");
        assertAll(
                () -> assertEquals(money("20.00"), q.merchandise(), "merchandise"),
                () -> assertEquals(money("8.99"), q.shipping(), "shipping"),
                () -> assertEquals(money("3.77"), q.tax(), "tax"),
                () -> assertEquals(money("32.76"), q.total(), "total"));
    }
}
