# Baseline PIT attempts — both UNSUCCESSFUL

No baseline mutation report was produced during this experiment. Both runs below ended in
`BUILD FAILURE` before mutation analysis, because the baseline suite contains failing tests and
PIT requires a green suite. Neither run wrote to `evidence/mutation`.

| Folder | Command | Exit code | Outcome |
|---|---|---|---|
| `pit-default/` | `mvn clean test-compile org.pitest:pitest-maven:mutationCoverage` | 1 | **Unsuccessful.** "32 tests did not pass without mutation when calculating line coverage. Mutation testing requires a green suite." |
| `pit-skip-failing/` | `mvn clean test-compile org.pitest:pitest-maven:mutationCoverage -DskipFailingTests=true` | 1 | **Unsuccessful.** pitest-maven 1.17.3 does not bind `skipFailingTests` to a command-line property, so the flag had no effect and this run behaved like the default run: "31 tests did not pass without mutation …". The count differs from the first run (32 vs 31) because property P6 in `PricingServicePropertyTest` is seed-dependent. |

Note: after the `pit-skip-failing` run, a copy of the unchanged committed report was mistakenly
placed in `pit-skip-failing/report/` and then removed. It was never a new result; the committed
report remains in `evidence/mutation/` and is also copied to `committed-reports/mutation/`.

A further proposal (exclude every test class with a failure and run PIT on the remaining classes)
was **not run**, by decision of the project team. It would have excluded all PricingService tests,
so it could not support a PricingService comparison.

## Consequence

The PricingService before/after PIT comparison is **unavailable**. The committed report in
`evidence/mutation/` (31 mutants, 30 killed) was produced before this experiment by an unrecorded
procedure. Its embedded source shows it was generated from a temporarily corrected copy of the
services, which is why PIT could complete. It is preserved but is not used as a before/after
baseline.
