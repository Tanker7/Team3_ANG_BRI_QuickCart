package edu.testing.quickcart.service;

import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.Coupon;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.OrderQuote;
import edu.testing.quickcart.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Coupon eligibility, inclusive coupon dates, and coupon interactions with bulk discounts,
 * GOLD discounts, and shipping. Expected values follow PROJECT_SPECIFICATION.md; all quotes
 * use Ontario (13%) tax on merchandise plus shipping.
 */
class CouponPricingAiTest {

    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 6, 15);

    private final PricingService pricing = new PricingService();

    private static List<CartItem> cart(String unitPrice, int quantity) {
        return List.of(new CartItem(new Product("P1", "Product 1", new BigDecimal(unitPrice)), quantity));
    }

    private static Coupon coupon(String amountOff, LocalDate start, LocalDate end) {
        return new Coupon("SAVE", new BigDecimal(amountOff), start, end);
    }

    /** A coupon whose validity window comfortably contains ORDER_DATE. */
    private static Coupon activeCoupon(String amountOff) {
        return coupon(amountOff, ORDER_DATE.minusDays(5), ORDER_DATE.plusDays(5));
    }

    private OrderQuote quote(List<CartItem> items, CustomerTier tier, Coupon coupon, LocalDate date) {
        return pricing.quote(items, tier, coupon, "ON", date);
    }

    private static void assertMoney(String expected, BigDecimal actual, String field) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                field + ": expected " + expected + " but was " + actual);
    }

    private static void assertQuote(OrderQuote quote, String merchandise, String shipping, String tax, String total) {
        assertAll(
                () -> assertMoney(merchandise, quote.merchandise(), "merchandise"),
                () -> assertMoney(shipping, quote.shipping(), "shipping"),
                () -> assertMoney(tax, quote.tax(), "tax"),
                () -> assertMoney(total, quote.total(), "total"));
    }

    // --- Coupon minimum ($50.00 after discounts) ---

    @Test
    @DisplayName("Coupon applies when merchandise is exactly $50.00")
    void couponAppliesAtExactMinimum() {
        OrderQuote quote = quote(cart("50.00", 1), CustomerTier.STANDARD, activeCoupon("10.00"), ORDER_DATE);
        // 40.00 + 8.99 shipping; tax = 48.99 * 0.13 = 6.3687 -> 6.37
        assertQuote(quote, "40.00", "8.99", "6.37", "55.36");
    }

    @Test
    @DisplayName("Coupon does not apply when merchandise is $49.99")
    void couponNotAppliedJustBelowMinimum() {
        OrderQuote quote = quote(cart("49.99", 1), CustomerTier.STANDARD, activeCoupon("10.00"), ORDER_DATE);
        // tax = 58.98 * 0.13 = 7.6674 -> 7.67
        assertQuote(quote, "49.99", "8.99", "7.67", "66.65");
    }

    // --- Inclusive validity dates ---

    @Test
    @DisplayName("Coupon applies on its start date")
    void couponAppliesOnStartDate() {
        Coupon coupon = coupon("5.00", ORDER_DATE, ORDER_DATE.plusDays(10));
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, ORDER_DATE);
        // tax = 63.99 * 0.13 = 8.3187 -> 8.32
        assertQuote(quote, "55.00", "8.99", "8.32", "72.31");
    }

    @Test
    @DisplayName("Coupon applies on its end date")
    void couponAppliesOnEndDate() {
        Coupon coupon = coupon("5.00", ORDER_DATE.minusDays(10), ORDER_DATE);
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, ORDER_DATE);
        assertQuote(quote, "55.00", "8.99", "8.32", "72.31");
    }

    @Test
    @DisplayName("Single-day coupon applies on that day")
    void singleDayCouponApplies() {
        Coupon coupon = coupon("5.00", ORDER_DATE, ORDER_DATE);
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, ORDER_DATE);
        assertQuote(quote, "55.00", "8.99", "8.32", "72.31");
    }

    @Test
    @DisplayName("Coupon does not apply the day before its start date")
    void couponNotAppliedBeforeStartDate() {
        Coupon coupon = coupon("5.00", ORDER_DATE.plusDays(1), ORDER_DATE.plusDays(10));
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, ORDER_DATE);
        // tax = 68.99 * 0.13 = 8.9687 -> 8.97
        assertQuote(quote, "60.00", "8.99", "8.97", "77.96");
    }

    @Test
    @DisplayName("Coupon does not apply the day after its end date")
    void couponNotAppliedAfterEndDate() {
        Coupon coupon = coupon("5.00", ORDER_DATE.minusDays(10), ORDER_DATE.minusDays(1));
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.STANDARD, coupon, ORDER_DATE);
        assertQuote(quote, "60.00", "8.99", "8.97", "77.96");
    }

    // --- Eligibility uses merchandise after bulk and GOLD discounts ---

    @Test
    @DisplayName("Bulk discount can drop merchandise below the coupon minimum")
    void bulkDiscountMakesCartIneligible() {
        // 5.20 * 10 = 52.00, bulk 5% -> 49.40, below $50.00 so no coupon
        OrderQuote quote = quote(cart("5.20", 10), CustomerTier.STANDARD, activeCoupon("10.00"), ORDER_DATE);
        // tax = 58.39 * 0.13 = 7.5907 -> 7.59
        assertQuote(quote, "49.40", "8.99", "7.59", "65.98");
    }

    @Test
    @DisplayName("Coupon applies when merchandise after bulk discount is still at least $50.00")
    void couponAppliesAfterBulkDiscount() {
        // 5.30 * 10 = 53.00, bulk 5% -> 50.35, coupon -> 40.35
        OrderQuote quote = quote(cart("5.30", 10), CustomerTier.STANDARD, activeCoupon("10.00"), ORDER_DATE);
        // tax = 49.34 * 0.13 = 6.4142 -> 6.41
        assertQuote(quote, "40.35", "8.99", "6.41", "55.75");
    }

    @Test
    @DisplayName("GOLD discount can drop merchandise below the coupon minimum")
    void goldDiscountMakesCartIneligible() {
        // 55.00 * 0.90 = 49.50, below $50.00 so no coupon
        OrderQuote quote = quote(cart("55.00", 1), CustomerTier.GOLD, activeCoupon("10.00"), ORDER_DATE);
        // tax = 58.49 * 0.13 = 7.6037 -> 7.60
        assertQuote(quote, "49.50", "8.99", "7.60", "66.09");
    }

    @Test
    @DisplayName("Coupon applies after GOLD discount when merchandise is still at least $50.00")
    void couponAppliesAfterGoldDiscount() {
        // 60.00 * 0.90 = 54.00, coupon -> 50.00
        OrderQuote quote = quote(cart("60.00", 1), CustomerTier.GOLD, activeCoupon("4.00"), ORDER_DATE);
        // tax = 58.99 * 0.13 = 7.6687 -> 7.67
        assertQuote(quote, "50.00", "8.99", "7.67", "66.66");
    }

    @Test
    @DisplayName("Bulk, then GOLD, then coupon are applied in order")
    void bulkThenGoldThenCoupon() {
        // 10.00 * 10 = 100.00, bulk -> 95.00, GOLD -> 85.50, coupon -> 75.50
        OrderQuote quote = quote(cart("10.00", 10), CustomerTier.GOLD, activeCoupon("10.00"), ORDER_DATE);
        // tax = 84.49 * 0.13 = 10.9837 -> 10.98
        assertQuote(quote, "75.50", "8.99", "10.98", "95.47");
    }

    // --- Clamping and shipping after the coupon ---

    @Test
    @DisplayName("Coupon larger than merchandise clamps merchandise to zero")
    void couponLargerThanMerchandiseClampsToZero() {
        OrderQuote quote = quote(cart("50.00", 1), CustomerTier.STANDARD, activeCoupon("80.00"), ORDER_DATE);
        // shipping still charged; tax = 8.99 * 0.13 = 1.1687 -> 1.17
        assertQuote(quote, "0.00", "8.99", "1.17", "10.16");
    }

    @Test
    @DisplayName("Coupon can push merchandise below the free-shipping threshold")
    void couponRemovesFreeShipping() {
        // 110.00 - 15.00 = 95.00, below $100.00 so shipping is charged
        OrderQuote quote = quote(cart("110.00", 1), CustomerTier.STANDARD, activeCoupon("15.00"), ORDER_DATE);
        // tax = 103.99 * 0.13 = 13.5187 -> 13.52
        assertQuote(quote, "95.00", "8.99", "13.52", "117.51");
    }

    @Test
    @DisplayName("Merchandise of exactly $100.00 after the coupon ships free")
    void couponLeavingExactlyOneHundredShipsFree() {
        // 110.00 - 10.00 = 100.00, free shipping; tax = 100.00 * 0.13 = 13.00
        OrderQuote quote = quote(cart("110.00", 1), CustomerTier.STANDARD, activeCoupon("10.00"), ORDER_DATE);
        assertQuote(quote, "100.00", "0.00", "13.00", "113.00");
    }
}
