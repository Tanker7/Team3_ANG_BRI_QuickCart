# Generation context

## Generation prompt (used verbatim)

> Using the supplied QuickCart specification and PricingService/model source code, generate a small JUnit 5 test class for coupon eligibility, inclusive coupon validity dates, and interactions with bulk/GOLD discounts and shipping. Derive expected values from the specification. Include boundaries and meaningful assertions. Do not modify production code.

## Inputs supplied for generation

The specification and production source below are copied byte-for-byte from commit
`1ca7509e2e0e5d3c15eea226535d4733247631a6` (branch `angelina`) at generation time.
Existing tests were **not** part of the supplied input, but the generating model had already
read parts of `PricingServiceTest.java` and other tests earlier in the same session (see
`experiment-notes.md`), so the generation is repository-aware, not blind.

Note: the production source contains comments such as `// seeded boundary defect` that name the
seeded defects. Because they are part of the supplied source, the generator could see where the
defects are. This makes defect detection by the generated tests less meaningful as evidence of
independent test design.

### `PROJECT_SPECIFICATION.md`

SHA-256: `ef325d4703f39de6cf030bc3788965340b4dbaab774af5d9f0e4785e69a37803`

````markdown
# QuickCart Behavioural Specification

Students should treat this specification as authoritative. If implementation and specification disagree, the mismatch is a defect candidate.

## Pricing
1. Each line subtotal is `unit price × quantity`.
2. A **5% bulk discount** applies to a line when its quantity is **10 or more**.
3. A **GOLD** customer receives an additional **10% discount** on merchandise after any bulk discounts.
4. An active coupon is applied after bulk and GOLD discounts if discounted merchandise is at least **$50.00**. Coupon validity includes **both start and end dates**.
5. Discounted merchandise cannot become negative.
6. Shipping is **\$8.99**, but is free when discounted merchandise is **\$100.00 or more**.
7. Tax is applied to **discounted merchandise plus shipping**. Rates: ON 13%, BC 12%, AB 5%.
8. Tax is rounded to two decimal places using HALF_UP. The final total is merchandise + shipping + tax.

## Ordering
1. Every item must have sufficient inventory. An order requesting exactly the available quantity is valid.
2. If any item is out of stock, payment must not be attempted and inventory must not change.
3. If inventory is sufficient, payment authorization is attempted for the quoted total.
4. Inventory is reserved **only after payment authorization succeeds**.
5. If payment is declined, inventory must remain unchanged.

## Input constraints
- Cart must contain at least one item.
- Item quantity must be positive.
- Product price must be nonnegative.
- Supported tax provinces are ON, BC, and AB.

````

### `src/main/java/edu/testing/quickcart/service/PricingService.java`

SHA-256: `b55783fead2b90e52f744350f2b93619cf072f0cc2817e6f1151a58647bae2b0`

````java
package edu.testing.quickcart.service;

import edu.testing.quickcart.model.*;
import java.math.*;
import java.time.LocalDate;
import java.util.*;

public class PricingService {
    private static final BigDecimal BULK_RATE = new BigDecimal("0.05");
    private static final BigDecimal GOLD_RATE = new BigDecimal("0.10");
    private static final BigDecimal SHIPPING = new BigDecimal("8.99");
    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("100.00");
    private static final BigDecimal COUPON_MINIMUM = new BigDecimal("50.00");

    public OrderQuote quote(List<CartItem> items, CustomerTier tier, Coupon coupon,
                            String province, LocalDate orderDate) {
        Objects.requireNonNull(items); Objects.requireNonNull(tier);
        Objects.requireNonNull(province); Objects.requireNonNull(orderDate);
        if (items.isEmpty()) throw new IllegalArgumentException("cart must not be empty");

        BigDecimal merchandise = BigDecimal.ZERO;
        for (CartItem item : items) {
            BigDecimal line = item.product().unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
            if (item.quantity() > 10) { // seeded boundary defect
                line = line.multiply(BigDecimal.ONE.subtract(BULK_RATE));
            }
            merchandise = merchandise.add(line);
        }

        if (tier == CustomerTier.GOLD) {
            merchandise = merchandise.multiply(BigDecimal.ONE.subtract(GOLD_RATE));
        }

        if (coupon != null && isActive(coupon, orderDate)
                && merchandise.compareTo(COUPON_MINIMUM) >= 0) {
            merchandise = merchandise.subtract(coupon.amountOff());
            if (merchandise.signum() < 0) merchandise = BigDecimal.ZERO;
        }

        BigDecimal shipping = merchandise.compareTo(FREE_SHIPPING_THRESHOLD) > 0
                ? BigDecimal.ZERO : SHIPPING; // seeded threshold defect

        BigDecimal taxRate = taxRateFor(province);
        BigDecimal tax = merchandise.multiply(taxRate).setScale(2, RoundingMode.HALF_UP); // seeded tax-base defect
        merchandise = merchandise.setScale(2, RoundingMode.HALF_UP);
        shipping = shipping.setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = merchandise.add(shipping).add(tax).setScale(2, RoundingMode.HALF_UP);
        return new OrderQuote(merchandise, shipping, tax, total);
    }

    private boolean isActive(Coupon c, LocalDate d) {
        return d.isAfter(c.startDate()) && d.isBefore(c.endDate()); // seeded inclusivity defect
    }

    private BigDecimal taxRateFor(String province) {
        return switch (province.toUpperCase(Locale.ROOT)) {
            case "ON" -> new BigDecimal("0.13");
            case "BC" -> new BigDecimal("0.12");
            case "AB" -> new BigDecimal("0.05");
            default -> throw new IllegalArgumentException("unsupported province: " + province);
        };
    }
}

````

### `src/main/java/edu/testing/quickcart/model/CartItem.java`

SHA-256: `54089c153fcefd0abc35a6db37516428eebd59cfdd3bb471263994bb0c65a004`

````java
package edu.testing.quickcart.model;
import java.util.Objects;

public record CartItem(Product product, int quantity) {

    public CartItem {
        Objects.requireNonNull(product);
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be positive");
    }

}

````

### `src/main/java/edu/testing/quickcart/model/Coupon.java`

SHA-256: `3a0451465943bce7a3c88f46f9a454517963045cf10f04d9e4fd7e9f13a02294`

````java
package edu.testing.quickcart.model;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
public record Coupon(
        String code,
        BigDecimal amountOff,
        LocalDate startDate,
        LocalDate endDate
) {
    public Coupon {
        Objects.requireNonNull(code); Objects.requireNonNull(amountOff); Objects.requireNonNull(startDate); Objects.requireNonNull(endDate);
        if (code.isBlank()) throw new IllegalArgumentException("code must be nonblank");
        if (amountOff.signum() < 0) throw new IllegalArgumentException("amountOff must be nonnegative");
        if (endDate.isBefore(startDate)) throw new IllegalArgumentException("endDate before startDate");
    }
}

````

### `src/main/java/edu/testing/quickcart/model/CustomerTier.java`

SHA-256: `ad9a14dad22444a4c2557f34fe63c33ee9d3ef2a244a8170444ba0b3a67f99f6`

````java
package edu.testing.quickcart.model;

public enum CustomerTier { STANDARD, GOLD }

````

### `src/main/java/edu/testing/quickcart/model/OrderQuote.java`

SHA-256: `bae6664a1ba36599958fb88316f5a2c9444067ba5fe1dc2291daaeb355d0b8a6`

````java
package edu.testing.quickcart.model;

import java.math.BigDecimal;

public record OrderQuote(
        BigDecimal merchandise,
        BigDecimal shipping,
        BigDecimal tax,
        BigDecimal total)
{}

````

### `src/main/java/edu/testing/quickcart/model/Product.java`

SHA-256: `2ee565267003d8c4015fa49c2bcd76de4c3fa7c0b523c10365e8841e0022b003`

````java
package edu.testing.quickcart.model;
import java.math.BigDecimal;
import java.util.Objects;

public record Product(
        String id,
        String name,
        BigDecimal unitPrice
) {

    public Product {
        Objects.requireNonNull(id); Objects.requireNonNull(name); Objects.requireNonNull(unitPrice);
        if (id.isBlank() || name.isBlank()) throw new IllegalArgumentException("id/name must be nonblank");
        if (unitPrice.signum() < 0) throw new IllegalArgumentException("price must be nonnegative");
    }

}

````

