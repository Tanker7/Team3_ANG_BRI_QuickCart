package edu.testing.quickcart.service;

import edu.testing.quickcart.model.CartItem;
import edu.testing.quickcart.model.Coupon;
import edu.testing.quickcart.model.CustomerTier;
import edu.testing.quickcart.model.OrderQuote;
import edu.testing.quickcart.model.Product;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.RandomDistribution;
import net.jqwik.api.Tuple;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.statistics.Statistics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Property-based tests for {@link PricingService}.
 * <p>
 * Expected values are calculated independently from PROJECT_SPECIFICATION.md.
 * The specification only defines rounding for tax, so expected merchandise is kept at
 * full precision and rounded HALF_UP to two decimals once, at the end. Properties whose
 * outcome depends on a threshold comparison or on the tax base use cent-exact carts
 * (bulk lines priced in multiples of $0.20), so no rounding-stage assumption is needed.
 */
class PricingServicePropertyTest {

    private static final LocalDate BASE_DATE = LocalDate.of(2026, 1, 1);
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 9, 15);

    private static final BigDecimal BULK_FACTOR = new BigDecimal("0.95");
    private static final BigDecimal GOLD_FACTOR = new BigDecimal("0.90");
    private static final BigDecimal COUPON_MINIMUM = new BigDecimal("50.00");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("100.00");
    private static final BigDecimal SHIPPING = new BigDecimal("8.99");

    private final PricingService pricing = new PricingService();

    /** One generated cart line; product IDs are assigned by position so they are unique. */
    record Line(BigDecimal unitPrice, int quantity) {}

    record CouponCart(List<Line> lines, CustomerTier tier, BigDecimal amountOff) {}

    record CouponCase(Line line, CustomerTier tier, Coupon coupon) {}

    record FullOrder(List<Line> lines, CustomerTier tier, Coupon coupon, LocalDate orderDate, String province) {}

    // Property 1: whatever coupon is applied, merchandise is never negative.
    // Matters because an oversized coupon must not turn into a credit to the customer.
    @Property(tries = 100)
    void merchandiseIsNeverNegative(@ForAll("couponCarts") CouponCart c) {
        List<Line> lines = c.lines();
        CustomerTier tier = c.tier();
        BigDecimal amountOff = c.amountOff();
        // Window strictly contains the order date, so eligibility does not depend on date inclusivity.
        Coupon coupon = new Coupon("SAVE", amountOff, ORDER_DATE.minusDays(10), ORDER_DATE.plusDays(10));

        BigDecimal beforeCoupon = expectedDiscountedMerchandise(lines, tier);
        String couponCase = beforeCoupon.compareTo(COUPON_MINIMUM) < 0 ? "not eligible"
                : amountOff.compareTo(beforeCoupon) > 0 ? "eligible, clamped" : "eligible, not clamped";
        Statistics.label("coupon").collect(couponCase);
        Statistics.label("coupon").coverage(coverage -> {
            coverage.check("eligible, clamped").percentage(p -> p >= 10);
            coverage.check("eligible, not clamped").percentage(p -> p >= 10);
        });

        OrderQuote quote = pricing.quote(cart(lines), tier, coupon, "ON", ORDER_DATE);

        assertTrue(quote.merchandise().signum() >= 0, "merchandise was negative: " + quote.merchandise());
    }

    // Property 2: a line with quantity 10 or more gets 5% off.
    // Matters because quantity 10 is the boundary named in the specification.
    @Property(tries = 100)
    void bulkDiscountAppliesAtQuantityTenOrMore(@ForAll @IntRange(min = 1, max = 50_000) int priceCents,
                                                @ForAll @IntRange(min = 10, max = 100) int quantity) {
        Line line = new Line(money(priceCents), quantity);

        OrderQuote quote = pricing.quote(cart(List.of(line)), CustomerTier.STANDARD, null, "ON", ORDER_DATE);

        BigDecimal expected = round(line.unitPrice().multiply(BigDecimal.valueOf(quantity)).multiply(BULK_FACTOR));
        assertMoney(expected, quote.merchandise(), "merchandise for " + line);
    }

    // Property 3: a line with quantity 1-9 is charged at full price.
    // Matters because the discount must not leak below the boundary.
    @Property(tries = 100)
    void bulkDiscountDoesNotApplyBelowQuantityTen(@ForAll @IntRange(min = 1, max = 50_000) int priceCents,
                                                  @ForAll @IntRange(min = 1, max = 9) int quantity) {
        Line line = new Line(money(priceCents), quantity);

        OrderQuote quote = pricing.quote(cart(List.of(line)), CustomerTier.STANDARD, null, "ON", ORDER_DATE);

        BigDecimal expected = round(line.unitPrice().multiply(BigDecimal.valueOf(quantity)));
        assertMoney(expected, quote.merchandise(), "merchandise for " + line);
    }

    // Property 4: GOLD customers get 10% off merchandise that has already had bulk discounts applied.
    // Matters because the order of discounts changes the amount charged.
    @Property(tries = 100)
    void goldDiscountAppliesAfterBulkDiscount(@ForAll("goldLines") List<Line> lines) {
        OrderQuote quote = pricing.quote(cart(lines), CustomerTier.GOLD, null, "ON", ORDER_DATE);

        BigDecimal expected = round(sumOfLineTotals(lines).multiply(GOLD_FACTOR));
        assertMoney(expected, quote.merchandise(), "GOLD merchandise for " + lines);
    }

    // Property 5: discounted merchandise of $100.00 or more ships free.
    // Matters because $100.00 exactly is included in the free-shipping range.
    @Property(tries = 100)
    void merchandiseOfOneHundredOrMoreShipsFree(@ForAll("lineAtOrAboveFreeShipping") Line line) {
        OrderQuote quote = pricing.quote(cart(List.of(line)), CustomerTier.STANDARD, null, "ON", ORDER_DATE);

        assertMoney(BigDecimal.ZERO, quote.shipping(),
                "shipping for " + line + " (expected merchandise " + sumOfLineTotals(List.of(line)) + ")");
    }

    // Property 6: discounted merchandise below $100.00 pays $8.99 shipping.
    // Matters because the threshold must use merchandise after bulk discounts.
    @Property(tries = 100)
    void merchandiseBelowOneHundredPaysStandardShipping(@ForAll("lineBelowFreeShipping") Line line) {
        OrderQuote quote = pricing.quote(cart(List.of(line)), CustomerTier.STANDARD, null, "ON", ORDER_DATE);

        assertMoney(SHIPPING, quote.shipping(),
                "shipping for " + line + " (expected merchandise " + sumOfLineTotals(List.of(line)) + ")");
    }

    // Property 7: Ontario tax is 13% of discounted merchandise plus shipping.
    @Property(tries = 100)
    void ontarioTaxIsThirteenPercent(@ForAll("centExactLines") List<Line> lines) {
        assertTaxForProvince(lines, "ON", new BigDecimal("0.13"));
    }

    // Property 8: British Columbia tax is 12% of discounted merchandise plus shipping.
    @Property(tries = 100)
    void britishColumbiaTaxIsTwelvePercent(@ForAll("centExactLines") List<Line> lines) {
        assertTaxForProvince(lines, "BC", new BigDecimal("0.12"));
    }

    // Property 9: Alberta tax is 5% of discounted merchandise plus shipping.
    @Property(tries = 100)
    void albertaTaxIsFivePercent(@ForAll("centExactLines") List<Line> lines) {
        assertTaxForProvince(lines, "AB", new BigDecimal("0.05"));
    }

    // Property 10: a coupon is active on both its start date and its end date (including same-day coupons).
    // Matters because customers using a coupon on its first or last day must still get the discount.
    @Property(tries = 100)
    void couponStartAndEndDatesAreInclusive(@ForAll("couponEligibleCases") CouponCase c) {
        Coupon coupon = c.coupon();
        BigDecimal beforeCoupon = expectedDiscountedMerchandise(List.of(c.line()), c.tier());
        BigDecimal expected = round(beforeCoupon.subtract(coupon.amountOff()).max(BigDecimal.ZERO));

        Statistics.label("validity period")
                .collect(coupon.startDate().equals(coupon.endDate()) ? "same day" : "multiple days");

        for (LocalDate orderDate : List.of(coupon.startDate(), coupon.endDate())) {
            OrderQuote quote = pricing.quote(cart(List.of(c.line())), c.tier(), coupon, "ON", orderDate);
            assertMoney(expected, quote.merchandise(), "merchandise on " + orderDate + " for " + c);
        }
    }

    // Property 11: tax is charged on merchandise plus shipping, not merchandise alone.
    // Matters because omitting shipping from the tax base undercharges tax on every order that pays shipping.
    @Property(tries = 100)
    void taxIncludesShipping(@ForAll("centExactLines") List<Line> lines,
                             @ForAll("provinces") String province) {
        BigDecimal rate = taxRate(province);
        BigDecimal merchandise = sumOfLineTotals(lines);
        BigDecimal shipping = expectedShipping(merchandise);

        Statistics.label("shipping").collect(shipping.signum() == 0 ? "free" : "charged");
        Statistics.label("shipping").coverage(coverage -> coverage.check("charged").percentage(p -> p >= 20));

        OrderQuote quote = pricing.quote(cart(lines), CustomerTier.STANDARD, null, province, ORDER_DATE);

        BigDecimal expectedTax = round(merchandise.add(shipping).multiply(rate));
        BigDecimal merchandiseOnlyTax = round(merchandise.multiply(rate));
        assertMoney(expectedTax, quote.tax(), province + " tax on merchandise " + merchandise + " + shipping "
                + shipping + " (merchandise-only tax would be " + merchandiseOnlyTax + ")");
    }

    // Property 12: the total is exactly merchandise + shipping + tax, in whole cents.
    // Matters because the amount sent for payment must match the itemised quote.
    @Property(tries = 100)
    void totalEqualsSumOfComponents(@ForAll("fullOrders") FullOrder order) {
        OrderQuote quote = pricing.quote(cart(order.lines()), order.tier(), order.coupon(),
                order.province(), order.orderDate());

        BigDecimal components = quote.merchandise().add(quote.shipping()).add(quote.tax());
        assertMoney(components, quote.total(), "total for " + order);
        assertTrue(quote.total().stripTrailingZeros().scale() <= 2, "total not in whole cents: " + quote.total());
    }

    @Provide
    Arbitrary<List<Line>> anyLines() {
        return Combinators.combine(
                        Arbitraries.integers().between(0, 20_000).withDistribution(RandomDistribution.uniform()),
                        Arbitraries.integers().between(1, 20))
                .as((cents, quantity) -> new Line(money(cents), quantity))
                .list().ofMinSize(1).ofMaxSize(3);
    }

    /** Coupon amounts range from 0 to twice the pre-coupon merchandise, so partial and clamped cases both occur. */
    @Provide
    Arbitrary<CouponCart> couponCarts() {
        return Combinators.combine(anyLines(), Arbitraries.of(CustomerTier.class))
                .flatAs((lines, tier) -> {
                    int maxCents = expectedDiscountedMerchandise(lines, tier).movePointRight(2)
                            .multiply(BigDecimal.valueOf(2)).setScale(0, RoundingMode.CEILING).intValueExact();
                    return Arbitraries.integers().between(0, Math.max(maxCents, 1))
                            .withDistribution(RandomDistribution.uniform())
                            .map(cents -> new CouponCart(lines, tier, money(cents)));
                });
    }

    @Provide
    Arbitrary<List<Line>> goldLines() {
        return Combinators.combine(Arbitraries.integers().between(1, 50_000), quantitiesAroundBulkBoundary())
                .as((cents, quantity) -> new Line(money(cents), quantity))
                .list().ofMinSize(1).ofMaxSize(3);
    }

    /** Cart lines whose discounted totals are whole cents: bulk lines are priced in multiples of $0.20. */
    @Provide
    Arbitrary<List<Line>> centExactLines() {
        return centExactLine().list().ofMinSize(1).ofMaxSize(3);
    }

    /** Single cent-exact lines built directly so that discounted merchandise is at least $100.00. */
    @Provide
    Arbitrary<Line> lineAtOrAboveFreeShipping() {
        return quantitiesAroundBulkBoundary().flatMap(quantity -> quantity >= 10
                // bulk total in cents = twenties * quantity * 19
                ? Arbitraries.integers().between(ceilDiv(10_000, 19 * quantity), 500)
                        .map(twenties -> new Line(money(20L * twenties), quantity))
                : Arbitraries.integers().between(ceilDiv(10_000, quantity), 50_000)
                        .map(cents -> new Line(money(cents), quantity)));
    }

    /** Single cent-exact lines built directly so that discounted merchandise is below $100.00. */
    @Provide
    Arbitrary<Line> lineBelowFreeShipping() {
        return quantitiesAroundBulkBoundary().flatMap(quantity -> quantity >= 10
                ? Arbitraries.integers().between(1, 9_999 / (19 * quantity))
                        .map(twenties -> new Line(money(20L * twenties), quantity))
                : Arbitraries.integers().between(1, 9_999 / quantity)
                        .map(cents -> new Line(money(cents), quantity)));
    }

    /** A single line and tier whose discounted merchandise is at least $50.00, plus any valid coupon. */
    @Provide
    Arbitrary<CouponCase> couponEligibleCases() {
        return Combinators.combine(
                        Arbitraries.integers().between(1, 30),
                        Arbitraries.of(CustomerTier.class),
                        coupons())
                .flatAs((quantity, tier, coupon) -> {
                    int minCents = minimumCentsForCoupon(quantity, tier);
                    return Arbitraries.integers().between(minCents, minCents + 20_000)
                            .map(cents -> new CouponCase(new Line(money(cents), quantity), tier, coupon));
                });
    }

    @Provide
    Arbitrary<String> provinces() {
        return Arbitraries.of("ON", "BC", "AB");
    }

    @Provide
    Arbitrary<FullOrder> fullOrders() {
        return Combinators.combine(
                        anyLines(),
                        Arbitraries.of(CustomerTier.class),
                        coupons().injectNull(0.3),
                        Arbitraries.integers().between(0, 365).map(BASE_DATE::plusDays),
                        provinces())
                .as(FullOrder::new);
    }

    /** Quantities 1-30, with extra weight on 9, 10 and 11 around the bulk-discount boundary. */
    private static Arbitrary<Integer> quantitiesAroundBulkBoundary() {
        return Arbitraries.oneOf(Arbitraries.of(9, 10, 11), Arbitraries.integers().between(1, 30));
    }

    private static Arbitrary<Line> centExactLine() {
        Arbitrary<Line> withoutBulk = Combinators.combine(
                        Arbitraries.integers().between(1, 9),
                        Arbitraries.integers().between(1, 2_000))
                .as((quantity, cents) -> new Line(money(cents), quantity));
        Arbitrary<Line> withBulk = Combinators.combine(
                        Arbitraries.integers().between(10, 30),
                        Arbitraries.integers().between(1, 100))
                .as((quantity, twenties) -> new Line(money(20L * twenties), quantity));
        return Arbitraries.frequencyOf(Tuple.of(3, withoutBulk), Tuple.of(1, withBulk));
    }

    private static Arbitrary<Coupon> coupons() {
        Arbitrary<Integer> lengthInDays = Arbitraries.frequencyOf(
                Tuple.of(1, Arbitraries.just(0)),
                Tuple.of(3, Arbitraries.integers().between(1, 30)));
        return Combinators.combine(
                        Arbitraries.integers().between(0, 30_000),
                        Arbitraries.integers().between(0, 365),
                        lengthInDays)
                .as((cents, startOffset, length) -> {
                    LocalDate start = BASE_DATE.plusDays(startOffset);
                    return new Coupon("SAVE", money(cents), start, start.plusDays(length));
                });
    }

    private void assertTaxForProvince(List<Line> lines, String province, BigDecimal rate) {
        BigDecimal merchandise = sumOfLineTotals(lines);
        BigDecimal shipping = expectedShipping(merchandise);
        Statistics.label("shipping").collect(shipping.signum() == 0 ? "free" : "charged");

        OrderQuote quote = pricing.quote(cart(lines), CustomerTier.STANDARD, null, province, ORDER_DATE);

        BigDecimal expectedTax = round(merchandise.add(shipping).multiply(rate));
        assertMoney(expectedTax, quote.tax(), province + " tax for " + lines);
    }

    private static List<CartItem> cart(List<Line> lines) {
        List<CartItem> items = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String id = "P" + (i + 1);
            items.add(new CartItem(new Product(id, "Product " + id, lines.get(i).unitPrice()), lines.get(i).quantity()));
        }
        return items;
    }

    /** Line subtotal with the 5% bulk discount applied when quantity is 10 or more. */
    private static BigDecimal lineTotal(Line line) {
        BigDecimal subtotal = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()));
        return line.quantity() >= 10 ? subtotal.multiply(BULK_FACTOR) : subtotal;
    }

    private static BigDecimal sumOfLineTotals(List<Line> lines) {
        return lines.stream().map(PricingServicePropertyTest::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Merchandise after bulk and GOLD discounts, before any coupon. Not rounded. */
    private static BigDecimal expectedDiscountedMerchandise(List<Line> lines, CustomerTier tier) {
        BigDecimal merchandise = sumOfLineTotals(lines);
        return tier == CustomerTier.GOLD ? merchandise.multiply(GOLD_FACTOR) : merchandise;
    }

    private static BigDecimal expectedShipping(BigDecimal merchandise) {
        return merchandise.compareTo(FREE_SHIPPING_THRESHOLD) >= 0 ? BigDecimal.ZERO : SHIPPING;
    }

    private static BigDecimal taxRate(String province) {
        return switch (province) {
            case "ON" -> new BigDecimal("0.13");
            case "BC" -> new BigDecimal("0.12");
            case "AB" -> new BigDecimal("0.05");
            default -> throw new IllegalArgumentException(province);
        };
    }

    /** Smallest whole-cent unit price whose discounted line total reaches the $50.00 coupon minimum. */
    private static int minimumCentsForCoupon(int quantity, CustomerTier tier) {
        BigDecimal factor = BigDecimal.valueOf(quantity);
        if (quantity >= 10) factor = factor.multiply(BULK_FACTOR);
        if (tier == CustomerTier.GOLD) factor = factor.multiply(GOLD_FACTOR);
        return new BigDecimal(5_000).divide(factor, 0, RoundingMode.CEILING).intValueExact();
    }

    private static int ceilDiv(int dividend, int divisor) {
        return (dividend + divisor - 1) / divisor;
    }

    private static BigDecimal money(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }

    private static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Compares numerically so that 8.99 and 8.990 are treated as equal. */
    private static void assertMoney(BigDecimal expected, BigDecimal actual, String description) {
        assertEquals(0, expected.compareTo(actual), description + ": expected " + expected + " but was " + actual);
    }
}
