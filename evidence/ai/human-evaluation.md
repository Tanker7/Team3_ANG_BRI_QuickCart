# Part 7 — AI-assisted testing experiment: human evaluation

> **Who wrote this?** The team wrote this summary of the experiment findings. The AI tool's own
> self-evaluation, with the full evidence, tables and reasoning, is in `self-evaluation.md`.

## Experiment setup

We used Claude Code (reported model: `claude-opus-5-5`) to generate 15 JUnit tests in
`CouponPricingAiTest` for coupon eligibility, inclusive coupon dates, and interactions with
bulk/GOLD discounts, shipping, and tax. Prompts, original output, logs, and evaluation are saved
under `evidence/ai`. The tests run through the opt-in `ai-experiment` Maven profile.

## Correctness and defect detection

The candidate compiled without setup errors. All 15 tests failed on the original implementation,
exposing four already-known defects: bulk discount missing at quantity 10, excluded coupon boundary
dates, shipping charged at exactly $100, and shipping omitted from tax. The automated specification
calculator reported all 60 expected quote values correct. No assertion repairs were made; changing
correct expectations would hide defects. These checks were run by the AI, and we reviewed their results
as part of this evaluation.

## Useful additions

Two tests added scenarios not specifically asserted by the baseline: a bulk discount making a cart
ineligible for a coupon, and merchandise reaching exactly $100 after a coupon. Another test added
tax and total assertions when a coupon reduces merchandise to zero. These additions found no new
defects.

## Redundancy, missed cases, and weaknesses

Nine tests repeated existing behaviours. Three were partly covered by property tests, and one was
mostly covered but added zero-merchandise tax/total assertions. Missed cases included multi-line
carts, coupon eligibility at exactly $50 after discounts, zero-value coupons, and provinces other
than ON. Checking all four quote fields in every test made tax failures obscure the intended coupon
behaviour. In test 15, two defects cancelled in the tax field: incorrect shipping was charged but
omitted from tax, giving the expected $13 tax while shipping and total remained wrong.

## Coverage and mutation impact

The suite increased from 104 to 119 tests. In the recorded plain runs, failures increased from 31
to 46; an existing randomized property can add one failure on other seeds. JaCoCo stayed at 100%
instructions (522/522), branches (52/52), and lines (80/80): no structural coverage improvement.
PIT could not run on the failing original services, so six specification-based corrections were
applied in an isolated copy. On that same corrected code, BEFORE and AFTER each generated 31
mutants, killed 30, and left 1 survivor (96.8%, rounded to 97% in the report). Neither run had
uncovered mutants or timeout/error outcomes. The AI tests killed 16 mutants already killed by
baseline tests: zero additional kills. Repeated analyses gave the same mutant outcomes.

## Mutation scope and survivor

These mutation results apply only to the temporarily corrected version, not the supplied buggy
services. The patch, configurations, commands, and reports are under
`evidence/ai/mutation-comparison`. The original production files were preserved. The remaining
negative-merchandise boundary mutant (`< 0` changed to `<= 0`) was judged equivalent because
clamping an already-zero amount does not change the final quote; this is a reasoned
interpretation, not a tool-proven result.

## Trust and limitations

We would not accept the generated tests without review. The same model generated the tests,
checked them, and wrote the evaluation; it had seen existing tests and seeded-defect comments. This
was one generation with unknown sampling settings. Property inputs were randomized between PIT
runs, although repeated analyses matched. The evaluation therefore supports a limited conclusion:
AI suggested some useful combinations but added no newly detected defects, structural coverage, or
mutant kills.
