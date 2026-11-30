# Part 7 — AI-assisted testing experiment: self-evaluation

> **Team evaluation:** the team's own written evaluation of these findings is in
> `human-evaluation.md`. This file is the AI tool's self-evaluation, kept as it was written.

> **Who wrote this?** Everything below was written by the AI tool that also generated the
> tests (Claude Code, model `claude-opus-5-5`). It is a **self-evaluation** backed by automated
> checks (Maven runs, an independent spec calculator, JaCoCo, PIT). The team has since carried out its
> own human review of these findings; see **`human-evaluation.md`**. §4 is the checklist the AI
> proposed for that review.
>
> **Update (2026-11-29, later session):** the PIT before/after comparison, earlier recorded as
> unavailable, was completed on a **temporarily corrected copy** of QuickCart, at the team's request.
> See §6, §10 and `mutation-comparison/README.md`. The original services in `src/main/java` were not
> changed. The original prompt, generated output and earlier evidence were left unchanged.
>
> **Update (calculation review):** `calculation-review.md` is a further *AI* review (not human
> verification). It recalculates tests 8, 12, 13 and 15 and re-checks the coverage claims. It
> corrected the redundant-test list in §4, §6 and §8 (test 3 added). All other findings were
> confirmed unchanged.

## 1. Scope and setup

- **Area:** `PricingService` coupon eligibility ($50.00 minimum after discounts), inclusive coupon
  dates, and how coupons interact with bulk discounts, GOLD discounts and the free-shipping threshold.
- **New or extension:** a new experiment. No `evidence/ai` folder or earlier AI-experiment
  artifacts existed.
- **Repository:** commit `1ca7509`, branch `angelina`. The working tree also contained the
  uncommitted Part 6 property tests (`baseline/git-state.txt`). Those are part of the baseline suite.
- **Generator:** Claude Code with `claude-opus-5-5`, one attempt, sampling settings unknown
  (`experiment-notes.md`). The instruction mentions Cursor, but Cursor was not used.
- **Generation inputs:** the prescribed prompt plus the specification, `PricingService` and the model
  classes (`generation-context.md`).
- **Repository-aware generation:** the same model had seen parts of the existing tests and had
  written the Part 6 property tests earlier in the session. The production source's
  `// seeded … defect` comments were part of the input.
- **How the AI tests run:** the tests live in `generated-tests/java/…/CouponPricingAiTest.java` and
  run only under the opt-in Maven profile `ai-experiment`. Without `-Pai-experiment` they are
  not compiled; this was checked by compiling once without and once with the profile (0 vs 1 class).
  The profile also sends the JaCoCo report to `evidence/ai/...`, so the committed
  `evidence/coverage` is not overwritten. The default build is otherwise unchanged.

## 2. Baseline evidence (`baseline/`)

| Item | Result |
|---|---|
| Plain suite: `mvn clean test` | exit 1; **104 tests, 31 failures**, 0 errors (`test-output.txt`, `failing-tests.txt`) |
| Coverage run: `mvn clean test -Dmaven.test.failure.ignore=true` | exit 0; 104 tests, **32 failures**. The extra failure is property P6 in `PricingServicePropertyTest`, which only fails on some random seeds. |
| JaCoCo (current) | instructions 522/522, branches 52/52, lines 80/80 = **100%** (`coverage/jacoco.csv`) |
| JaCoCo (committed report) | also 100%. Line totals differ slightly (`PricingService` 37 vs 36 lines, `OrderService` 17 vs 15), because it was generated from a temporarily corrected copy of the services (the report's embedded source shows the corrected code). Preserved in `committed-reports/coverage`. |
| PIT | **No baseline report.** Both attempts were unsuccessful because PIT requires a green suite (`PIT-ATTEMPTS.md`). |
| PIT (committed report) | 31 mutants, 30 killed. It was made by an unrecorded procedure, so it is preserved in `committed-reports/mutation` but **not used** as a baseline. |

The failures above are confirmed to predate the AI tests by the baseline run itself. They trace to
six seeded production defects:

| ID | Location | Defect |
|---|---|---|
| D1 | `PricingService.java:24` | bulk discount uses `> 10` instead of `>= 10` |
| D2 | `PricingService.java:52` | coupon start and end dates are treated as exclusive |
| D3 | `PricingService.java:41` | free shipping uses `> 100` instead of `>= 100` |
| D4 | `PricingService.java:44` | tax is charged on merchandise only, not merchandise + shipping |
| D5 | `OrderService.java:23` | an order for exactly the available stock is rejected |
| D6 | `OrderService.java:28-29` | inventory is reserved before payment is authorized |

D5 and D6 are outside this experiment's scope.

## 3. Original candidate findings (`original-run/`)

Command: `mvn clean test -Pai-experiment -Dtest=CouponPricingAiTest -Dai.coverage.dir=…/original-run/coverage`,
run in isolation, apart from the unrelated failing tests. Exit 1. **15 tests, 15 failures.**

- **Compilation or setup errors:** none.
- **Incorrect tests or expected values:** none found. All 60 expected values match the
  independent calculator (`spec-check.jsh`, `spec-check-output.txt`).
- **Correct tests that expose production defects:** all 15.

Per-test breakdown. "Baseline already covers" means the same behaviour is already exercised,
whatever the test is called. `PST` = `PricingServiceTest`; `PSPT` = `PricingServicePropertyTest`.

| # | AI test | Failing fields (expected → actual) | Defect | Baseline already covers? |
|---|---|---|---|---|
| 1 | couponAppliesAtExactMinimum | tax 6.37→5.20, total | D4 | Yes: PST TC_PS_16 ($50.00 eligible) |
| 2 | couponNotAppliedJustBelowMinimum | tax 7.67→6.50, total | D4 | Yes: TC_PS_15 ($49.99) |
| 3 | couponAppliesOnStartDate | **merch 55.00→60.00**, tax, total | D2, D4 | Yes: TC_PS_24 |
| 4 | couponAppliesOnEndDate | **merch 55.00→60.00**, tax, total | D2, D4 | Yes: TC_PS_26 |
| 5 | singleDayCouponApplies | **merch 55.00→60.00**, tax, total | D2, D4 | Partly: no example test, but PSPT P10 generates same-day windows (its shrunk baseline counterexample is one) |
| 6 | couponNotAppliedBeforeStartDate | tax 8.97→7.80, total | D4 | Yes: TC_PS_21, TC_PS_23 |
| 7 | couponNotAppliedAfterEndDate | tax 8.97→7.80, total | D4 | Yes: TC_PS_27 |
| 8 | bulkDiscountMakesCartIneligible | **merch 49.40→42.00**, tax, total | D1, D4 | **No.** Baseline has GOLD-makes-ineligible (TC_PS_29) but never bulk-makes-ineligible. PSPT P10 only generates eligible carts. |
| 9 | couponAppliesAfterBulkDiscount | **merch 40.35→43.00**, tax, total | D1, D4 | Partly: TC_PS_28 is bulk+GOLD+coupon; PSPT P10 generates STANDARD bulk carts with coupons |
| 10 | goldDiscountMakesCartIneligible | tax 7.60→6.44, total | D4 | Yes: TC_PS_29 (identical cart) |
| 11 | couponAppliesAfterGoldDiscount | tax 7.67→6.50, total | D4 | Partly: no example of GOLD + coupon without bulk; PSPT P10 generates such cases |
| 12 | bulkThenGoldThenCoupon | **merch 75.50→80.00**, tax, total | D1, D4 | Yes: TC_PS_28 (same cart, $5 coupon) |
| 13 | couponLargerThanMerchandiseClampsToZero | tax 1.17→0.00, total | D4 | Mostly: TC_PS_20 and TC_PS_32 check merchandise and shipping; **tax/total at zero merchandise** are new |
| 14 | couponRemovesFreeShipping | tax 13.52→12.35, total | D4 | Yes: TC_PS_30 and TC_PS_41 (105−10 = 95; same tax and total) |
| 15 | couponLeavingExactlyOneHundredShipsFree | **shipping 0.00→8.99**, total 113.00→121.99 | D3 | **No.** Baseline tests the $100.00 boundary only without a coupon (TC_PS_34, PSPT P5). |

Test 15's **tax** assertion passes only because two defects cancel out. Production charges
shipping when it shouldn't (D3), but then leaves shipping out of the tax (D4), which lands on the
correct 13.00.

## 4. Human-review checklist (proposed for the team; the team's review is in `human-evaluation.md`)

- [ ] Recalculate by hand at least tests 8, 12, 13 and 15 from `PROJECT_SPECIFICATION.md`, and spot-check the others.
- [ ] Confirm the reading that coupon eligibility uses merchandise *after* bulk and GOLD discounts but *before* the coupon (spec Pricing §4).
- [ ] Confirm a same-day coupon (start = end) is valid. The spec doesn't forbid it, and `Coupon` accepts it.
- [ ] Confirm the zero-merchandise case should still charge $8.99 shipping and tax that shipping (test 13).
- [ ] Check the "Baseline already covers?" column against `PricingServiceTest` and the Part 6 property tests.
- [ ] Check that the failures map to defects D1–D4 as claimed and that no new defect is reported.
- [ ] Decide whether to keep the redundant tests (1, 2, 3, 4, 6, 7, 10, 12, 14) or drop them.
- [ ] Decide whether the AI tests should ever be moved into `src/test/java`. They currently live only under the opt-in profile.
- [ ] Review the `ai-experiment` profile added to `pom.xml`, and confirm the default build is unaffected for you.
- [ ] Review `mutation-comparison/corrected-services.patch` against the specification, and the ambiguities listed in `mutation-comparison/README.md`.
- [ ] Check the equivalence argument for the surviving mutant (`PricingService` line 37) yourselves.
- [ ] Confirm that the mutation comparison is always presented as results for a *temporarily corrected* QuickCart, never for the original services.

## 5. Repairs and reasons

None (`repairs.md`). The expected values are correct and every failure is a real defect, so
changing expectations would hide defects. Design weaknesses are recorded in §8 instead.

## 6. Before/after comparison

| Measure | Baseline | After (baseline + AI tests) | Change |
|---|---|---|---|
| Tests run | 104 | 119 | +15 |
| Failures (plain run) | 31 | 46 | +15 (all in `CouponPricingAiTest`) |
| PricingService defects detected | D1, D2, D3, D4 | D1, D2, D3, D4 | **No new defect** |
| New scenarios (not already exercised) | — | 2 fully new (tests 8, 15); 3 partly covered by property tests (5, 9, 11); 1 mostly covered but with new tax/total assertions (13); 9 redundant | small |
| JaCoCo instructions | 522/522 (100%) | 522/522 (100%) | **0** |
| JaCoCo branches | 52/52 (100%) | 52/52 (100%) | **0** |
| JaCoCo lines | 80/80 (100%) | 80/80 (100%) | **0** |
| PIT on the original (buggy) services | unavailable | unavailable | **No claim possible** (PIT needs a green suite) |
| PIT on the temporarily corrected copy: mutants | 31 | 31 | 0 |
| PIT on the temporarily corrected copy: killed / survived / no coverage / timed out or error | 30 / 1 / 0 / 0 | 30 / 1 / 0 / 0 | **0 additional kills** |

`baseline/coverage/jacoco.csv` and `after/coverage/jacoco.csv` are byte-identical. The PIT rows
labelled "temporarily corrected copy" are described in §10. They concern corrected code, not the
original services.

## 7. What the AI did well (self-assessment)

- **Correct values:** every expected value was derived correctly from the specification, and all
  amounts are whole cents, so the tests don't depend on an unstated rounding order.
- **Meaningful boundaries:** $49.99 and $50.00 for coupon eligibility, the day before/start/end/day
  after for dates, a same-day window, and $100.00 exactly after a coupon.
- **Interactions, not just units:** it targeted cases where one rule changes another rule's input
  (a discount pushing the cart below the coupon minimum; a coupon pushing the cart across the
  shipping threshold).
- **Clear tests:** readable names, a worked calculation in a comment on each test, and value-based
  `BigDecimal` comparison (`compareTo`), so 8.99 and 8.990 compare equal.

## 8. Useful additions, and missed, redundant or misleading cases

**Useful additions:**
- **Test 8:** the bulk discount at quantity 10 decides coupon eligibility. This shows D1 changing
  *which rule applies*, not just the price, a consequence no baseline test shows.
- **Test 15:** free shipping evaluated after a coupon, at exactly $100.00. This exposes D3 through
  the coupon path.
- **Test 13:** asserts tax and total when the coupon clamps merchandise to zero.

**Redundant:** tests 1, 2, 3, 4, 6, 7, 10, 12 and 14 repeat behaviour that `PricingServiceTest` already
checks, often with near-identical carts. Test 14 even reproduces TC_PS_41's tax and total exactly.
Test 12's cart is also quoted in full by `OrderServiceIntegrationTest` TC_OSI_06 (with a $5 coupon).
*(Corrected in `calculation-review.md`: test 3 was missing from this list although §3 marks it
as covered by TC_PS_24.)*

**Missed:**
- Eligibility at exactly $50.00 *after* a discount. The $50.00 boundary is tested only without
  discounts; a whole-cent example needs a multi-line cart.
- Multi-line carts. Bulk is per line, so (for example) 5 + 5 units of one product get no bulk
  discount, and that changes coupon eligibility.
- Other edge cases: a GOLD + bulk cart made ineligible; a $0.00 coupon; GOLD with a clamped coupon.
- The 99.99 / 100.00 pair around the shipping threshold after a coupon.
- Provinces other than ON; coupon dates combined with bulk or GOLD.

**Weak, misleading or unsupported:**
- **All-field assertions blur the diagnosis.** Every test asserts all four quote fields, so the
  single tax defect D4 makes all 15 fail. Eight tests have correct coupon behaviour and fail only
  on tax/total. A reader of the report can't tell coupon defects from tax defects without opening
  each failure. The assertions are correct, but they don't isolate the coupon behaviour.
- **One assertion passes by accident:** test 15's tax passes only because D3 and D4 cancel (§3).
- **Unsupported assumptions:** none found.

## 9. Were the expected values correct?

Yes, all 60. They were checked by the independent calculator (`original-run/spec-check.jsh`),
which implements the specification directly. This is an automated self-check and still needs the
human recalculation in §4.

## 10. Coverage and mutation impact

- **Coverage:** zero improvement. Baseline and after are both 100% instruction, branch and line
  coverage for the same 10 classes, with the same JaCoCo version and agent settings. The only
  difference is where the report is written. The AI tests add assertions on new combinations
  (tests 8, 13, 15) without executing any new code.
- **Mutation testing on the original services: unavailable.** PIT won't start with failing tests,
  and the baseline has 31–32 of them (`baseline/PIT-ATTEMPTS.md`). The team decided not to run a
  reduced passing-classes-only comparison, because it would have excluded every PricingService
  test. All 15 AI tests also fail on the unmutated original code. **No mutation claim is made
  about the original buggy services.**

### 10a. Mutation testing performed on a temporarily corrected version of QuickCart

Evidence: `mutation-comparison/` (README, patch, logs, complete reports).

- **Why corrections were needed:** PIT needs a green suite. The only failures were correct tests
  exposing seeded defects D1–D6. The team's rule is not to weaken, exclude or re-baseline those
  tests, so the defects were corrected instead, from the specification, in a throwaway copy
  (`mutation-comparison/corrected-services.patch`, six small changes in `PricingService` and
  `OrderService`). The original services were not modified. Their SHA-256 values match the
  pre-task values.
- **Baseline on corrected code:** 104/104 baseline tests and 15/15 AI tests pass without any test
  change. P6's saved failing seed `-2296464337262305439` reproduces the failure on the buggy code
  (try 15, `Line[10.20, 10]`) and passes on the corrected code. So that failure was caused by
  defect D1, not by an incorrect oracle.
- **Comparison:** the same corrected code, PIT 1.17.3 settings, target classes, default mutators
  and baseline test selection were used in both runs. The only difference is that AFTER adds
  `CouponPricingAiTest` through the existing `ai-experiment` profile. PIT discovered all 15 AI tests
  in AFTER (`linecoverage.xml`: 119 vs 104 tests).

  | | BEFORE | AFTER |
  |---|---|---|
  | Mutants | 31 | 31 |
  | Killed | 30 | 30 |
  | Survived | 1 | 1 |
  | No coverage | 0 | 0 |
  | Timed out / errors | 0 | 0 |
  | Score | 97% | 97% |

- **Additional mutants killed: 0.** All 31 mutants matched by class, method, descriptor, line,
  mutator and instruction index, and none changed status. The AI tests kill 16 mutants, all of
  which baseline tests also kill. Repeating both analyses gave identical per-mutant results.
- **The survivor** is `PricingService.quote` line 37, `ConditionalsBoundaryMutator`
  (`merchandise.signum() < 0` → `<= 0`). It survives in both runs. It is judged **equivalent**:
  replacing a zero with `BigDecimal.ZERO` changes only the scale, and every later output is
  compared with `compareTo` or rounded to 2 places. The argument is in
  `mutation-comparison/README.md`. It is reasoning, not a tool result, and it is not a test gap
  the AI could have filled.
- **Interpretation:** the baseline already killed every non-equivalent mutant, so the AI tests
  could add only redundant kills. Mutation testing, like coverage, does not show the value of the
  three useful scenarios in §8. Those scenarios are more relevant to the seeded defects, which
  this mutation analysis does not measure.
- **Seeds:** jqwik 1.9.2 has no global fixed seed, so the property tests used random seeds in each
  PIT run. `.jqwik-database` was reset before each run, the runs were repeated, and every kill is
  attributed to named tests through the full mutation matrix.
- **Committed report:** `evidence/mutation` has the same totals and the same survivor location,
  but it came from an unrecorded procedure and its per-line listing differs. It is not used here.

## 11. Can these tests be trusted without human review?

**No.** Specifically:
- The values were right this time, but that was established by the generator checking its own work.
- The generator could see the seeded-defect comments and had already found the defects in Part 6,
  so "it found the bugs" is not evidence that it can find unknown bugs.
- About half the cases duplicate existing tests.
- The all-field assertions hide which rule is broken.
- Spec interpretations (§4) need a person to confirm them.

## 12. Limitations

- One generation, one model, unknown sampling settings, no repetitions. The results don't generalize.
- The generation was repository-aware, and the input source contained comments naming the defects.
- The same model generated the tests, evaluated them and wrote this report.
- The baseline includes randomized jqwik properties, so failure counts vary by one between runs
  (31 vs 32) depending on the seed. `.jqwik-database` was reset to its committed state before each
  run so runs don't reuse earlier failing samples.
- No mutation comparison is possible on the original services (§10). The comparison in §10a is
  for a temporarily corrected copy only. Its corrections are one reading of the specification
  (ambiguities are listed in `mutation-comparison/README.md`), and mutants of the original
  defective lines were never generated.
- PIT used the default mutator group (31 mutants). Stronger groups were not run.
- The PIT runs, the corrections and their analysis were also done by the AI tool, not by the team.
- 100% baseline coverage leaves no room for coverage gains, so coverage can't show this experiment's value.
