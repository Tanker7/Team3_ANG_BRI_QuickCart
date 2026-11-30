// Independent spec calculator for the 15 candidate cases (single line, ON 13%). Does not call PricingService.
import java.math.*;
BigDecimal r(BigDecimal v) { return v.setScale(2, RoundingMode.HALF_UP); }
String spec(String name, String price, int qty, boolean gold, String coupon, boolean couponActive) {
    BigDecimal m = new BigDecimal(price).multiply(BigDecimal.valueOf(qty));
    if (qty >= 10) m = m.multiply(new BigDecimal("0.95"));
    if (gold) m = m.multiply(new BigDecimal("0.90"));
    if (coupon != null && couponActive && m.compareTo(new BigDecimal("50.00")) >= 0)
        m = m.subtract(new BigDecimal(coupon)).max(BigDecimal.ZERO);
    BigDecimal ship = m.compareTo(new BigDecimal("100.00")) >= 0 ? BigDecimal.ZERO : new BigDecimal("8.99");
    BigDecimal tax = r(m.add(ship).multiply(new BigDecimal("0.13")));
    BigDecimal total = r(m).add(r(ship)).add(tax);
    return String.format("%-42s %8s %6s %6s %8s", name, r(m), r(ship), tax, total);
}
System.out.println(spec("couponAppliesAtExactMinimum", "50.00", 1, false, "10.00", true));
System.out.println(spec("couponNotAppliedJustBelowMinimum", "49.99", 1, false, "10.00", true));
System.out.println(spec("couponAppliesOnStartDate", "60.00", 1, false, "5.00", true));
System.out.println(spec("couponAppliesOnEndDate", "60.00", 1, false, "5.00", true));
System.out.println(spec("singleDayCouponApplies", "60.00", 1, false, "5.00", true));
System.out.println(spec("couponNotAppliedBeforeStartDate", "60.00", 1, false, "5.00", false));
System.out.println(spec("couponNotAppliedAfterEndDate", "60.00", 1, false, "5.00", false));
System.out.println(spec("bulkDiscountMakesCartIneligible", "5.20", 10, false, "10.00", true));
System.out.println(spec("couponAppliesAfterBulkDiscount", "5.30", 10, false, "10.00", true));
System.out.println(spec("goldDiscountMakesCartIneligible", "55.00", 1, true, "10.00", true));
System.out.println(spec("couponAppliesAfterGoldDiscount", "60.00", 1, true, "4.00", true));
System.out.println(spec("bulkThenGoldThenCoupon", "10.00", 10, true, "10.00", true));
System.out.println(spec("couponLargerThanMerchandiseClampsToZero", "50.00", 1, false, "80.00", true));
System.out.println(spec("couponRemovesFreeShipping", "110.00", 1, false, "15.00", true));
System.out.println(spec("couponLeavingExactlyOneHundredShipsFree", "110.00", 1, false, "10.00", true));
/exit
