# PIT before/after comparison for the Part 7 AI tests

> **Mutation testing performed on a temporarily corrected version of QuickCart.**
>
> These scores describe a copy of QuickCart in which the six seeded service defects (D1–D6) were
> corrected from `PROJECT_SPECIFICATION.md`, and only for the duration of this analysis. They are
> **not** mutation scores for the original buggy services in `src/main/java`, which were not
> modified. PIT cannot analyse the original services: it requires every test to pass on
> unmutated code, and 31–32 baseline tests fail there because they correctly expose the seeded
> defects (`../baseline/PIT-ATTEMPTS.md`).

## Result

| Measure | BEFORE (baseline suite) | AFTER (baseline + `CouponPricingAiTest`) |
|---|---|---|
| Tests in the suite | 104 | 119 |
| Mutants generated | 31 | 31 |
| Killed | 30 | 30 |
| Survived | 1 | 1 |
| No coverage | 0 | 0 |
| Timed out / memory error / run error | 0 / 0 / 0 | 0 / 0 / 0 |
| Mutation score | 97% (30/31) | 97% (30/31) |
| Line coverage (mutated classes) | 58/58 | 58/58 |
| Test executions during analysis | 899 | 1139 |

**Additional mutants killed by the AI tests: 0.** All 31 mutants were matched one-to-one by class,
method, method descriptor, line, mutator and instruction index (`analysis/comparison.txt`). No
mutant changed status. Each of the 16 mutants that an AI test kills is also killed by at least one
baseline test, so no mutant is killed only by the AI tests.

Both analyses were run twice. All four runs gave the same status for every mutant
(`analysis/stability-before.txt`, `analysis/stability-after.txt`, `analysis/comparison-run2.txt`).

### The surviving mutant (BEFORE and AFTER)

`edu.testing.quickcart.service.PricingService.quote`, line 37, `ConditionalsBoundaryMutator`:
`if (merchandise.signum() < 0) merchandise = BigDecimal.ZERO;` becomes `<= 0`.

**Assessment: equivalent mutant (reasoned, not proven by a tool).** The mutant changes behaviour
only when merchandise is exactly zero after the coupon. It then replaces one zero (for example
`0.00` or `0.0000`) with `BigDecimal.ZERO` of scale 0. Every later use gives the same value:

- the shipping test uses `compareTo`, which ignores scale;
- tax is `(merchandise + shipping) × rate` rounded to 2 places;
- merchandise and the total are rounded to 2 places.

The `OrderQuote` is therefore identical, so no test can kill this mutant. It is not a test gap.

### Did the AI tests run under PIT?

Yes. In the AFTER run, PIT's line-coverage export (`after/run1/report/linecoverage.xml`) lists 119
distinct tests, including all 15 `CouponPricingAiTest` methods. All 15 appear as killing tests in
`after/run1/report/mutations.xml`. The BEFORE run lists 104 tests and no AI test. The existing
`ai-experiment` profile already put the AI tests in `target/test-classes`, where PIT's
`targetTests` pattern `edu.testing.quickcart.*` finds them. **No change to `pom.xml` was needed.**

## Why temporary corrections were needed

PIT's first step runs the whole suite on unmutated code and stops if any test fails. On the
original services, the baseline suite has 31 failures, or 32 when jqwik property P6 hits a failing
seed. The AI candidate adds 15 more. Every one of those failures is a correct test exposing a
seeded defect, so weakening or excluding the tests would have destroyed the evidence. The only
way to get a green suite without touching the tests was to correct the production code in a
throwaway copy.

## Corrections (`corrected-services.patch`)

Each correction follows a specification rule and makes the smallest change:

| ID | File | Original | Corrected | Spec |
|---|---|---|---|---|
| D1 | `PricingService` | `quantity() > 10` | `quantity() >= 10` | Pricing 2 |
| D2 | `PricingService.isActive` | `isAfter(start) && isBefore(end)` | `!isBefore(start) && !isAfter(end)` | Pricing 4 |
| D3 | `PricingService` | `compareTo(100.00) > 0` | `>= 0` | Pricing 6 |
| D4 | `PricingService` | tax on `merchandise` | tax on `merchandise.add(shipping)` | Pricing 7 |
| D5 | `OrderService` | `available <= quantity` → out of stock | `available < quantity` | Ordering 1 |
| D6 | `OrderService` | reserve, then authorize | authorize, then reserve only on approval | Ordering 3–5 |

The `// seeded … defect` comments were removed with the lines they described. Nothing else in the
production code changed. The patch applies cleanly to commit `1ca7509` (`git apply --check`), and
the patched files' hashes are recorded in `provenance.txt`.

### Test oracles and specification ambiguities

- **Incorrect test oracles found: none.** With the corrected services, all 104 baseline tests and
  all 15 AI tests passed with no change to any test or expected value (`before/test-run`,
  `after/test-run`). This shows that the tests agree with *this reading* of the specification. It is
  not an independent proof that every oracle is right.
- **Ambiguities, settled by keeping the existing implementation's choice:**
  1. *Rounding stage.* The spec defines rounding only for tax. Merchandise stays unrounded through
     the coupon minimum, shipping threshold and tax base, and is rounded at the end, as in the
     original code. The property tests use cent-exact carts so they don't depend on this choice.
  2. *Free-shipping base.* "Discounted merchandise" is read as merchandise after the coupon. The
     original code does the same, and AI tests 14 and 15 rely on it.
  3. *Coupon eligibility base.* This is merchandise after bulk and GOLD discounts, before the coupon.
  4. *Same-day coupons* (start = end) are valid. `Coupon` allows them and the spec doesn't forbid them.
  5. *Reservation failure after payment approval.* The spec doesn't say what to do (refund or
     retry), and no test covers it. The correction doesn't add handling.

## Property P6 and seeds

P6 (`PricingServicePropertyTest.merchandiseBelowOneHundredPaysStandardShipping`) failed in the
earlier baseline coverage run with seed `-2296464337262305439`, shrunk sample
`Line[unitPrice=10.20, quantity=10]` (`../baseline/coverage-output.txt`). The expected value was
right: 10 × 10.20 × 0.95 = 96.90 < 100, so shipping is $8.99. The failure came from D1: without the
bulk discount, merchandise was $102.00 and shipped free.

To check that seed, a separate throwaway tree pinned it on P6 (`p6-seed-check/seed-pin.diff`; the
suite in `src/test/java` was not modified):

| Code | Seed | Result |
|---|---|---|
| original (buggy) | `-2296464337262305439` | **fails** at try 15, same sample `Line[10.20, 10]`: reproduces the saved log |
| corrected | `-2296464337262305439` | passes, 100 tries |
| corrected | `-1625867308875089207` | passes, 100 tries (seed from `../baseline/test-output.txt`) |
| corrected | `7594821744712232460` | passes, 100 tries (seed from `../after/test-output.txt`) |
| corrected | `-7707444056400929950` | passes, 100 tries (seed from `../after/coverage-output.txt`) |

**Seeds during PIT.** jqwik 1.9.2 has no global fixed-seed setting, so pinning seeds would have
meant editing tests. The property tests therefore used fresh random seeds in each PIT run. This was
controlled for in three ways:

- `.jqwik-database` was reset to its committed state before every run;
- both analyses were repeated, with identical per-mutant results;
- the full mutation matrix attributes every kill to named tests, so no kill was credited to the
  AI tests by chance.

The seeds used in the corrected-suite runs are in `before/test-run/output.txt` and
`after/test-run/output.txt`.

## Layout

| Path | Contents |
|---|---|
| `corrected-services.patch` | Exact production correction (only `PricingService`, `OrderService`) |
| `provenance.txt` | Original commit, uncommitted inputs with SHA-256, file hashes, tool versions |
| `before/test-run/`, `after/test-run/` | Corrected-copy test runs: command + exit code, full log, surefire reports |
| `before/run1/`, `before/run2/` | BEFORE PIT runs: `command.txt` (+ exit code), `output.txt`, complete `report/` (HTML, `mutations.xml`, `mutations.csv`, `linecoverage.xml`) |
| `after/run1/`, `after/run2/` | AFTER PIT runs, same contents |
| `before/config.txt`, `after/config.txt`, `*/effective-pom.xml` | PIT configuration; the pitest plugin section of the two effective POMs is identical |
| `analysis/CompareMutants.java` | Mutant matcher (class, method, descriptor, line, mutator, indexes) |
| `analysis/comparison.txt` | BEFORE run1 vs AFTER run1, per-mutant, with AI killing tests |
| `analysis/comparison-run2.txt`, `analysis/stability-*.txt` | Run 2 comparison and run-to-run stability checks |
| `p6-seed-check/` | P6 seed-pin diff and the five single-property logs |

## Reproduction

Use Git Bash, from a **separate** directory. Never run this in the project working tree.

```
git clone <path-to-repo> qc-corrected && cd qc-corrected
git checkout 1ca7509e2e0e5d3c15eea226535d4733247631a6
# copy in the uncommitted inputs listed in provenance.txt (pom.xml, the three
# *PropertyTest.java files, evidence/ai/) and check their SHA-256 values
git apply evidence/ai/mutation-comparison/corrected-services.patch

# corrected suites (BEFORE/AFTER test runs)
git checkout -- .jqwik-database && mvn -B clean test
git checkout -- .jqwik-database && mvn -B clean test -Pai-experiment "-Dai.coverage.dir=$PWD/target/ai-coverage"

# PIT (report is written to evidence/mutation of the copy; copy it out after each run)
PIT="-DoutputFormats=HTML,XML,CSV -DfullMutationMatrix=true -DexportLineCoverage=true"
git checkout -- .jqwik-database && rm -rf evidence/mutation && mvn -B clean test-compile org.pitest:pitest-maven:mutationCoverage $PIT
git checkout -- .jqwik-database && rm -rf evidence/mutation && mvn -B clean test-compile org.pitest:pitest-maven:mutationCoverage $PIT -Pai-experiment

# comparison
java evidence/ai/mutation-comparison/analysis/CompareMutants.java <before>/mutations.xml <after>/mutations.xml
```

The `rm -rf evidence/mutation` step applies only to the throwaway copy. It stops stale files from
an earlier report from mixing into the new one.

## Limitations

- These results are for corrected code. Mutants on the original buggy lines (for example,
  `> 10` itself) were never generated.
- With 30/31 killed before the AI tests were added, and the one survivor equivalent, the
  baseline left no killable mutant. The AI tests could add at most redundant kills.
- The default mutator group produced only 31 mutants. Stronger groups (e.g. `STRONGER`, `ALL`) were
  not run; they might separate the suites, but were not part of this comparison.
- The committed `evidence/mutation` report (also 31 mutants, 30 killed, survivor at
  `PricingService` line 37) came from the partner's earlier, unrecorded temporary correction. Its
  per-line listing differs from this run. It is preserved, but it is not used in this comparison.
- The same AI tool that wrote the tests ran this analysis and wrote this document. The team's
  review of these results is in `../human-evaluation.md`.
