# Calculation review of AI tests 8, 12, 13 and 15

> **This is an additional AI review, not independent human verification.** It was written on
> 2026-11-29 by Claude Code (`claude-opus-5-5`), the same tool that generated
> `CouponPricingAiTest` and wrote `self-evaluation.md`. It re-derives values by hand from
> `PROJECT_SPECIFICATION.md` and re-reads the baseline tests. It does not replace the team's own
> review, which is in `human-evaluation.md`.

Sources: `generated-tests/java/edu/testing/quickcart/service/CouponPricingAiTest.java` (identical to
`original-output.java.txt`, SHA-256 `28c9fd43…0b28`); `src/test/java/edu/testing/quickcart/service/PricingServiceTest.java`
(`PST`); `PricingServicePropertyTest.java` (`PSPT`); `OrderServiceIntegrationTest.java` (`OSIT`);
recorded results in `original-run/edu.testing.quickcart.service.CouponPricingAiTest.txt`.
No tests, production code or earlier evidence were changed.

## 1. Which tests are 8, 12, 13 and 15

The numbering in `self-evaluation.md` §3 was checked against the source, not assumed. It matches
source order (methods 1–15 at lines 63–192), and each name in the §3 table matches the method at
that position.

| # | Method (line) | Inputs |
|---|---|---|
| 8 | `bulkDiscountMakesCartIneligible` (125) | 1 line: $5.20 × 10; STANDARD; coupon $10.00, 2026-06-10..2026-06-20; order 2026-06-15; ON |
| 12 | `bulkThenGoldThenCoupon` (161) | 1 line: $10.00 × 10; GOLD; coupon $10.00, 2026-06-10..2026-06-20; order 2026-06-15; ON |
| 13 | `couponLargerThanMerchandiseClampsToZero` (172) | 1 line: $50.00 × 1; STANDARD; coupon $80.00, 2026-06-10..2026-06-20; order 2026-06-15; ON |
| 15 | `couponLeavingExactlyOneHundredShipsFree` (189) | 1 line: $110.00 × 1; STANDARD; coupon $10.00, 2026-06-10..2026-06-20; order 2026-06-15; ON |

Every coupon comes from `activeCoupon` (`ORDER_DATE ± 5 days`), so the order date lies strictly
inside the window. The date rule (Pricing §4, "includes both start and end dates") is satisfied
however inclusivity is read, so none of these four tests exercises the date boundary.

## 2. Independent recalculation (spec rules in brackets)

### Test 8: `bulkDiscountMakesCartIneligible`

| Step | Calculation | Result |
|---|---|---|
| Line subtotal [P1] | 5.20 × 10 | 52.00 |
| Bulk [P2] | quantity 10 ≥ 10 → 52.00 × 0.95 | 49.40 |
| GOLD [P3] | STANDARD, none | 49.40 |
| Coupon [P4] | active (06-10 ≤ 06-15 ≤ 06-20); 49.40 < 50.00 → **not eligible** | 49.40 |
| Clamp [P5] | not needed | 49.40 |
| Shipping [P6] | 49.40 < 100.00 | 8.99 |
| Tax [P7, P8] | (49.40 + 8.99) × 0.13 = 58.39 × 0.13 = 7.5907 → HALF_UP | 7.59 |
| Total [P8] | 49.40 + 8.99 + 7.59 | 65.98 |

Assertions: merchandise 49.40, shipping 8.99, tax 7.59, total 65.98. **All four match.**

### Test 12: `bulkThenGoldThenCoupon`

| Step | Calculation | Result |
|---|---|---|
| Line subtotal [P1] | 10.00 × 10 | 100.00 |
| Bulk [P2] | 10 ≥ 10 → 100.00 × 0.95 | 95.00 |
| GOLD [P3] | 95.00 × 0.90 | 85.50 |
| Coupon [P4] | active; 85.50 ≥ 50.00 → eligible; 85.50 − 10.00 | 75.50 |
| Clamp [P5] | not needed | 75.50 |
| Shipping [P6] | 75.50 < 100.00 (the undiscounted 100.00 does not count) | 8.99 |
| Tax [P7, P8] | (75.50 + 8.99) × 0.13 = 84.49 × 0.13 = 10.9837 → HALF_UP | 10.98 |
| Total [P8] | 75.50 + 8.99 + 10.98 | 95.47 |

Assertions: 75.50 / 8.99 / 10.98 / 95.47. **All four match.**

### Test 13: `couponLargerThanMerchandiseClampsToZero`

| Step | Calculation | Result |
|---|---|---|
| Line subtotal [P1] | 50.00 × 1 | 50.00 |
| Bulk [P2] | quantity 1 < 10, none | 50.00 |
| GOLD [P3] | STANDARD, none | 50.00 |
| Coupon [P4] | active; 50.00 ≥ 50.00 → eligible (exact boundary); 50.00 − 80.00 | −30.00 |
| Clamp [P5] | cannot be negative | 0.00 |
| Shipping [P6] | 0.00 < 100.00; the spec has no exception for empty merchandise | 8.99 |
| Tax [P7, P8] | (0.00 + 8.99) × 0.13 = 1.1687 → HALF_UP | 1.17 |
| Total [P8] | 0.00 + 8.99 + 1.17 | 10.16 |

Assertions: 0.00 / 8.99 / 1.17 / 10.16. **All four match.** Note that this test is also an
eligibility-boundary case ($50.00 exactly) as well as a clamp case.

### Test 15: `couponLeavingExactlyOneHundredShipsFree`

| Step | Calculation | Result |
|---|---|---|
| Line subtotal [P1] | 110.00 × 1 | 110.00 |
| Bulk [P2] | quantity 1 < 10, none | 110.00 |
| GOLD [P3] | STANDARD, none | 110.00 |
| Coupon [P4] | active; 110.00 ≥ 50.00 → eligible; 110.00 − 10.00 | 100.00 |
| Clamp [P5] | not needed | 100.00 |
| Shipping [P6] | 100.00 ≥ 100.00 → free | 0.00 |
| Tax [P7, P8] | (100.00 + 0.00) × 0.13 = 13.00 (exact) | 13.00 |
| Total [P8] | 100.00 + 0.00 + 13.00 | 113.00 |

Assertions: 100.00 / 0.00 / 13.00 / 113.00. **All four match.**

### Rounding and interpretation notes

- **Rounding stage.** The spec defines rounding only for tax (P8). It doesn't say whether
  merchandise is rounded before the coupon check, the shipping check or the tax calculation. In
  all four tests every intermediate amount is exactly whole cents (52.00 × 0.95 = 49.40; 95.00 × 0.90
  = 85.50), so rounding merchandise early, late or never gives the same results. **No choice was
  needed here.**
- **Tax rounding mode.** The unrounded taxes are 7.5907, 10.9837, 1.1687 and 13.00. None is a
  half-cent tie, so HALF_UP, HALF_EVEN and HALF_DOWN all give the same result. Only truncation would
  differ (1.1687 → 1.16 in test 13), and truncation contradicts P8.
- **Which "discounted merchandise" sets free shipping.** P4 uses "discounted merchandise" to mean
  after bulk and GOLD but *before* the coupon. P5 and P7 can only mean after the coupon. P6 doesn't
  say which. The AI tests and `PST` TC_PS_30 ("Evaluates shipping after coupon discounts") use the
  after-coupon reading. For tests 8, 12, 13 and 15 the two readings give the same shipping.
  Before and after the coupon, merchandise is 49.40/49.40, 85.50/75.50, 50.00/0.00 and
  110.00/100.00, so each pair falls on the same side of $100. The
  reading *does* matter for test 14 (`couponRemovesFreeShipping`, $110 − $15) and for TC_PS_30/41.
  Under the before-coupon reading, those would ship free with tax 12.35 and total 107.35. This is a
  spec ambiguity for the team to settle, not an error in these four tests.
- **Zero merchandise still pays shipping** (test 13). This follows directly from P6, but it is an
  interpretation the team should confirm (`self-evaluation.md` §4 already lists it).

## 3. Checking the evaluation's claims

### 3a. Are tests 8 and 15 genuinely additional? **Confirmed.**

- **Test 8** (bulk discount makes the cart ineligible) [P2, P4]. Baseline coupon-eligibility
  examples (`PST` TC_PS_15–17) use quantity 1. The only ineligible-after-discount example is GOLD
  (TC_PS_29). The bulk + coupon examples (TC_PS_28, `OSIT` TC_OSI_06) are eligible. Among property
  tests, `couponEligibleCases` (P10) generates only eligible carts by construction
  (`minimumCentsForCoupon`). `merchandiseIsNeverNegative` (P1) and `totalEqualsSumOfComponents` (P12)
  do generate ineligible bulk carts, but they assert only non-negativity and the sum of
  components, so they would not fail if a coupon were wrongly applied. No baseline test asserts
  that a bulk discount removes coupon eligibility.
- **Test 15** (coupon brings merchandise to exactly $100.00) [P4, P6]. The baseline tests $100.00
  only without a coupon (`PST` TC_PS_34; P5 `merchandiseOfOneHundredOrMoreShipsFree`, STANDARD, no
  coupon). The coupon-and-shipping examples reach $95.00 (TC_PS_30, TC_PS_41). P12 might hit this
  case at random but checks only the sum. The claim holds.

### 3b. Are the eight listed tests redundant? **Confirmed for all eight, but the list is incomplete.**

| # | AI method | Baseline doing the same thing | Verdict |
|---|---|---|---|
| 1 | `couponAppliesAtExactMinimum` | `PST` TC_PS_16 ($50.00, eligible) [P4] | redundant for coupon behaviour |
| 2 | `couponNotAppliedJustBelowMinimum` | `PST` TC_PS_15 ($49.99) [P4] | redundant |
| 4 | `couponAppliesOnEndDate` | `PST` TC_PS_26 (2026-11-10 = end date) [P4] | redundant |
| 6 | `couponNotAppliedBeforeStartDate` | `PST` TC_PS_21 (start = order + 1), TC_PS_23 [P4] | redundant |
| 7 | `couponNotAppliedAfterEndDate` | `PST` TC_PS_27 (2026-11-11, end + 1) [P4] | redundant |
| 10 | `goldDiscountMakesCartIneligible` | `PST` TC_PS_29: same cart ($55.00 GOLD); coupon $5 vs $10, both ineligible [P3, P4] | redundant |
| 12 | `bulkThenGoldThenCoupon` | `PST` TC_PS_28 (same cart, $5 coupon), and `OSIT` TC_OSI_06 (same cart, $5 coupon, **all four quote fields** asserted: 80.50 / 8.99 / 11.63 / 101.12) [P2–P4, P6–P8] | redundant, more strongly than §3 states |
| 14 | `couponRemovesFreeShipping` | `PST` TC_PS_30 and TC_PS_41 (105 − 10 = 95.00; same 8.99 / 13.52 / 117.51) [P4, P6, P7] | redundant |

The AI versions add tax and total assertions for carts the baseline checks only by
merchandise. Tax on merchandise plus shipping is itself covered elsewhere (TC_PS_36–41, P7–P9,
P11), so this adds no new behaviour.

**Disagreement: test 3 is missing from the list.** `couponAppliesOnStartDate` ($60.00, coupon
$5.00 starting on the order date) mirrors `PST` TC_PS_24 (2026-11-01, the start date → 55.00)
exactly, just as test 4 mirrors TC_PS_26. `self-evaluation.md` §3 itself marks test 3 "Yes: TC_PS_24",
but §4 and §8 then leave it out. The §6 count is also inconsistent: "4 partly new (5, 9, 11 …; 13)"
counts test 13 twice. The 15 tests break down as 9 redundant (1, 2, 3, 4, 6, 7, 10, 12, 14),
2 fully new (8, 15), 3 partly covered (5, 9, 11), and 1 mostly covered with new tax/total
assertions (13). See §4 for the correction.

### 3c. Are tests 5, 9 and 11 partly covered by property tests? **Confirmed.**

All three are covered by P10, `couponStartAndEndDatesAreInclusive` (`PSPT` lines 159–174). Its
generator is `couponEligibleCases`: quantity 1–30, either tier, a price at or above the coupon
minimum, and coupons from `coupons()`. It asserts **merchandise only**, on the start and end dates.
The AI tests also assert shipping, tax and total, which is why they are only partly covered.

- **Test 5** (`singleDayCouponApplies`) [P4]. `coupons()` gives a window length of 0 days with
  weight 1 in 4, so same-day coupons are generated. The baseline P10 counterexample in
  `baseline/failing-tests.txt` (`startDate=2026-01-01, endDate=2026-01-01`) is one of them.
  Partly covered.
- **Test 9** (`couponAppliesAfterBulkDiscount`) [P2, P4]. Quantities ≥ 10 with STANDARD occur.
  `minimumCentsForCoupon` includes the bulk factor, so bulk carts just above the minimum are
  possible. Example coverage of bulk + coupon exists only together with GOLD (TC_PS_28,
  TC_OSI_06). Partly covered.
- **Test 11** (`couponAppliesAfterGoldDiscount`) [P3, P4]. GOLD with quantity < 10 occurs. No
  example test applies a coupon to GOLD without bulk (TC_PS_29 is the ineligible case). Partly
  covered.

### 3d. Do two defects cancel in test 15's tax? **Confirmed. The wording is accurate.**

Defects, as listed in `self-evaluation.md` §2: D3 is `PricingService.java:40–41` (`> 100` instead
of `>= 100`; §2 cites line 41, where the comparison's continuation and comment are), and D4 is
`PricingService.java:44` (tax on merchandise only). Same input as test 15:

| Calculation | Shipping | Tax base | Tax | Total |
|---|---|---|---|---|
| Specification (P6, P7) | 100.00 ≥ 100 → 0.00 | 100.00 + 0.00 = 100.00 | 13.00 | 113.00 |
| Production (D3 + D4) | 100.00 is not > 100 → **8.99** | merchandise only = 100.00 | **13.00** | 121.99 |
| D3 alone (D4 fixed) | 8.99 | 100.00 + 8.99 = 108.99 | 14.1687 → 14.17 | 123.16 |
| D4 alone (D3 fixed) | 0.00 | 100.00 | 13.00 | 113.00 |

The recorded production result (`original-run/…CouponPricingAiTest.txt`) is shipping 8.99 and
total 121.99, and the tax assertion passes. That matches the production row. D3 wrongly adds
$8.99 shipping, and D4 leaves that shipping out of the tax base, so the tax lands on the correct
13.00. To be precise: D4 on its own makes no difference here, because correct shipping is zero.
The tax passes because D4 hides D3's effect on tax. This is what `self-evaluation.md` §3 and §8 say.
No change needed.

### Other observations (no change made)

- Recorded production outputs for the four tests all match a hand calculation of the defective
  code. Test 8: 52.00 gets no bulk (D1) → coupon applies → 42.00, tax 5.46, total 56.45. Test 12:
  100.00 → GOLD 90.00 → 80.00, tax 10.40, total 99.39. Test 13: tax 0.00, total 8.99. Test 15: as
  above. They also match the defect attributions in `self-evaluation.md` §3.
- The §3 entry for test 10 says "identical cart". The cart is identical, but the coupon amount
  differs ($10 vs $5). Since both are ineligible, this doesn't affect the redundancy claim.

## 4. Changes made to `self-evaluation.md`

Only the incorrect claim from §3b was corrected:

1. **§4 checklist:** the redundant-test list is now `1, 2, 3, 4, 6, 7, 10, 12, 14`. Reason: test 3
   repeats `PST` TC_PS_24, as §3 of the evaluation already states.
2. **§6 table, "New scenarios" row:** restated as 2 fully new (8, 15), 3 partly covered (5, 9, 11),
   1 mostly covered with new tax/total assertions (13), and 9 redundant. Reason: the old text
   counted test 13 twice and didn't add up to 15.
3. **§8 "Redundant":** test 3 added (nine tests), and `OSIT` TC_OSI_06 cited as a full-quote
   duplicate of test 12's cart. Reason: same as item 1. TC_OSI_06 is cited because "already
   checks" should name every baseline test that checks it.

All other findings in `self-evaluation.md` were confirmed and left as they were. `repairs.md`,
the original output, the tests and the production code were not touched.

## 5. Still for the team to review

- Recalculate at least one of these four by hand yourselves. This document is not that check.
- Settle the P6 ambiguity: is free shipping decided by merchandise before or after the coupon?
  It decides test 14, TC_PS_30 and TC_PS_41, but not tests 8, 12, 13 or 15.
- Confirm that zero merchandise still pays $8.99 shipping and the tax on it (test 13).
- Decide whether to keep the nine redundant tests.
