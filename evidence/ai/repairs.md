# Repairs

**No repair was made.** There is no `repaired-output.java.txt`. The executable test
`generated-tests/java/edu/testing/quickcart/service/CouponPricingAiTest.java` is byte-identical to
`original-output.java.txt` (SHA-256 `28c9fd43…0b28`).

## Why no repair was justified

- **Compilation and setup:** no errors. The class compiled and all 15 tests were discovered under
  the `ai-experiment` profile (`original-run/output.txt`).
- **Expected values:** all 60 asserted values (merchandise, shipping, tax and total for 15 tests)
  match an independent recalculation from the specification (`original-run/spec-check.jsh`,
  output in `original-run/spec-check-output.txt`). The calculator implements the spec directly
  and does not call `PricingService`. Every intermediate amount is a whole number of cents, so
  no rounding-order assumption is involved.
- **Failures:** all 15 tests fail, and every failing assertion traces to one of four seeded
  production defects (see `self-evaluation.md`). Changing expectations to match the production
  output would make correct tests wrong, which the experiment rules forbid.

## Weaknesses recorded but deliberately not "repaired"

1. **Every test asserts the full quote (merchandise, shipping, tax, total).** Because of the
   tax-base defect, every test that charges shipping fails on tax and total. Eight tests whose
   coupon behaviour is actually correct therefore fail on tax/total alone. This hurts diagnosis
   (a coupon regression would be hidden among tax failures), but the assertions are correct.
   Removing them would weaken the tests, so they were kept.
2. **Several tests duplicate behaviour already in `PricingServiceTest`** (see the comparison in
   `self-evaluation.md`). Removing them is a team decision, not a correctness repair.
3. **Missing cases** (listed in `self-evaluation.md`) were not added. Adding new tests would make this
   a second, human-directed generation rather than a repair of the AI output.
