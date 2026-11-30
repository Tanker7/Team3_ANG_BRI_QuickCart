# QuickCart: Testing and Quality Evaluation

**EECS4313 Fall 2026, Section E. Group Project, Team 3 (Brian and Angelina)**

QuickCart is a small Java ordering system covering pricing, discounts, coupons, shipping, tax,
inventory and payment. We were given its source code and behavioural specification
(`PROJECT_SPECIFICATION.md`). We did not write the application. Our job was to test it.

The specification is authoritative. The implementation was **not** assumed to be correct, and the
production code in `src/main/java` has **not been modified**. Tests that fail are correct tests
exposing real defects (see [Defects found](#defects-found)). We did not change them to make the
build pass.

## Repository layout

```
Team3_BRI_ANG_QuickCart/
├── pom.xml                      Maven build (JUnit 5, Mockito, jqwik, JaCoCo, PIT)
├── README.md                    This file
├── PROJECT_SPECIFICATION.md     QuickCart behavioural specification (provided)
├── src/
│   ├── main/java/...            QuickCart production code (unchanged)
│   └── test/java/...            Our test suite
└── evidence/
    ├── coverage/                JaCoCo coverage report (open index.html)
    ├── mutation/                PIT mutation report (open index.html)
    └── ai/                      AI-assisted testing experiment: prompts, AI output, runs, evaluations
```

## Requirements

- Java 17 or newer (developed with JDK 23)
- Maven 3.9+

All other dependencies are downloaded by Maven. Run every command below from the project root.

> **PowerShell users:** wrap any argument containing `=` in quotes, e.g.
> `mvn clean test "-Dmaven.test.failure.ignore=true"`. Git Bash, cmd and macOS/Linux shells need no
> quotes.

## Running the tests

```
mvn clean test
```

**Expected result: 104 tests, 31 failures, and `BUILD FAILURE`.** This is intended. Every failure is
a test that correctly detects one of the six defects listed below. Occasionally a run shows
**32** failures, because one randomized property test (`PricingServicePropertyTest` P6) reaches
the bulk-discount defect only on some random seeds.

jqwik stores failing samples in `.jqwik-database` and replays them on the next run. To start from a
clean state, as was done for the recorded evidence:

```
git checkout -- .jqwik-database
```

Run a single test class:

```
mvn test -Dtest=PricingServiceTest
```

## Coverage (JaCoCo)

```
mvn clean test -Dmaven.test.failure.ignore=true
```

This writes the report to `evidence/coverage/index.html`. The flag lets the report be generated
even though tests fail. The suite reaches **100% instruction, branch and line coverage**. High
coverage alone does not show the suite is effective, which is why we also used mutation testing.

> The report step runs after the tests, so any run that gets past them (this command, or a single
> passing test class) overwrites the committed report in `evidence/coverage/`. Use
> `git checkout -- evidence/coverage` to restore it.

## Mutation testing (PIT)

PIT first runs the whole suite on unmutated code and stops if any test fails. Because our suite
correctly fails on the original defective code, **PIT cannot run on the original services.** We
did not weaken or remove the failing tests. Instead, mutation testing was run on a **temporarily
corrected copy** of QuickCart, in which the six defects were fixed according to the specification.
The fixes are in `evidence/ai/mutation-comparison/corrected-services.patch`.

**The committed reports in `evidence/mutation/` and `evidence/coverage/` were generated from this
corrected code**, so the source shown inside them differs from `src/main/java`.

To reproduce, work in a **separate copy** so the original production code stays untouched:

```
git clone https://github.com/Tanker7/quickcart-testing quickcart-corrected
cd quickcart-corrected
git apply evidence/ai/mutation-comparison/corrected-services.patch
mvn clean test-compile org.pitest:pitest-maven:mutationCoverage
```

The report is written to `evidence/mutation/index.html` in that copy.

**Result (corrected code): 31 mutants, 30 killed, 1 survived: 97% mutation score.** The survivor
(`PricingService` line 37, `< 0` changed to `<= 0` in the negative-merchandise clamp) is judged
equivalent: it only replaces a zero with another zero, so the quote is unchanged.

## AI-assisted testing experiment

Claude Code generated 15 JUnit tests for coupon pricing (`CouponPricingAiTest`). They are kept
separate from our suite and run only through an opt-in Maven profile:

```
mvn clean test -Pai-experiment
```

Expected: 119 tests (104 + 15) and 46 failures (occasionally 47, for the same seed reason as above).
All 15 AI tests fail because they also detect the existing defects. Without `-Pai-experiment` the
AI tests are not compiled, and the normal build is unaffected.

Start with `evidence/ai/human-evaluation.md` (our evaluation). `evidence/ai/README.md` lists every
artifact: the prompt, the unmodified AI output, the test runs, coverage and mutation comparisons,
and the AI tool's own self-evaluation.

## Test suite

| Test class | Type | What it covers |
|---|---|---|
| `model/ProductTest`, `CartItemTest`, `CouponTest` | Unit | Constructor validation: nulls, blanks, negative and zero values, date ranges |
| `infra/InMemoryInventoryTest` | Unit | Availability, reservations, exact-stock and over-stock boundaries, invalid quantities |
| `service/PricingServiceTest` | Unit, parameterized | Bulk discount boundary (9/10/11), GOLD discount, coupon minimum (49.99/50.00/50.01), coupon dates, free-shipping boundary (99.99/100.00/100.01), provincial tax, HALF_UP rounding, full quotes |
| `service/OrderServiceTest` | Unit with test doubles | Hand-written fake inventory and stub payment gateway that record calls and their order, verifying stock checks, payment amount, and that payment happens before reservation |
| `service/OrderServiceIntegrationTest` | Integration | Real `OrderService` + `PricingService` + `InMemoryInventory`, with only the payment gateway stubbed |
| `service/PricingServicePropertyTest` | Property-based (jqwik) | 12 properties, e.g. merchandise is never negative, bulk discount at quantity ≥ 10, tax includes shipping, total = merchandise + shipping + tax |
| `infra/InMemoryInventoryPropertyTest` | Property-based (jqwik) | A successful reservation never makes stock negative; a failed reservation leaves stock unchanged |
| `service/OrderServicePropertyTest` | Property-based (jqwik) | A declined payment never changes inventory |

## Defects found

| ID | Location | Specification | Actual behaviour |
|---|---|---|---|
| D1 | `PricingService.java:24` | Pricing 2: 5% bulk discount at quantity **10 or more** | Discount applies only above 10 (`> 10`) |
| D2 | `PricingService.java:52` | Pricing 4: coupon valid on **both** start and end dates | Start and end dates are excluded |
| D3 | `PricingService.java:40–41` | Pricing 6: free shipping at **$100.00 or more** | Shipping is charged at exactly $100.00 (`> 100`) |
| D4 | `PricingService.java:44` | Pricing 7: tax on merchandise **plus shipping** | Tax is charged on merchandise only |
| D5 | `OrderService.java:23` | Ordering 1: ordering exactly the available stock is valid | Exact-stock orders are rejected as out of stock (`<=`) |
| D6 | `OrderService.java:28–29` | Ordering 4–5: reserve inventory only after payment succeeds | Inventory is reserved before payment, so a declined payment still removes stock |

To see a defect's evidence, run its test class (e.g. `mvn test -Dtest=OrderServiceTest`). The
failure messages show the expected and actual values.
