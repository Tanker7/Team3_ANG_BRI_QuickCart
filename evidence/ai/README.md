# AI-assisted testing experiment (Part 7)

A controlled experiment on AI-generated JUnit tests for `PricingService`: coupon eligibility,
inclusive coupon dates, and interactions with bulk/GOLD discounts and shipping. Start with
`human-evaluation.md`, the team's summary of the findings. `self-evaluation.md` is the generating
tool's own, more detailed self-evaluation; its §4 holds the human-review checklist.

## Artifacts

| Path | Contents |
|---|---|
| `prompt.md` | The full experiment instruction and two later amendments, verbatim |
| `generation-context.md` | Generation prompt plus the exact spec and source supplied (with SHA-256 hashes) |
| `experiment-notes.md` | Tool, model, date, known and unknown settings, how the generation was done |
| `original-output.java.txt` | The original AI-generated test class, unchanged (hash in `original-output.sha256`) |
| `generated-tests/java/edu/testing/quickcart/service/CouponPricingAiTest.java` | The executable copy (identical to the original; no repair) |
| `repairs.md` | Why no repair was made |
| `calculation-review.md` | Additional **AI** review (not human verification): hand recalculation of tests 8, 12, 13, 15 and a re-check of the redundancy/coverage claims |
| `human-evaluation.md` | The team's evaluation of the experiment findings |
| `self-evaluation.md` | The AI tool's self-evaluation: findings, before/after comparison, limitations |
| `baseline/git-state.txt`, `baseline/versions.txt` | Commit, working-tree changes, Java/Maven/tool versions |
| `baseline/test-*.txt`, `baseline/failing-tests.txt`, `baseline/surefire-reports/` | Baseline suite run |
| `baseline/coverage-*.txt`, `baseline/coverage/` | Baseline JaCoCo run and report |
| `baseline/committed-reports/` | Copies of `evidence/coverage` and `evidence/mutation` as committed before the experiment |
| `baseline/PIT-ATTEMPTS.md`, `baseline/pit-default/`, `baseline/pit-skip-failing/` | Two **unsuccessful** PIT attempts on the original services (no report produced) |
| `original-run/` | The AI class run on its own, surefire reports, and the independent spec check (`spec-check.jsh`, `spec-check-output.txt`) |
| `after/` | Baseline suite plus AI tests: test run, coverage run, failing tests, surefire reports, JaCoCo report |
| `mutation-comparison/` | **Mutation testing performed on a temporarily corrected version of QuickCart**: correction patch, provenance, corrected-suite runs, BEFORE/AFTER PIT runs (complete reports, commands, configs, logs), per-mutant comparison, P6 seed check. See its `README.md`. |

## Maven profile

`pom.xml` has an opt-in profile, `ai-experiment`. It adds `evidence/ai/generated-tests/java` as a
test source (via `build-helper-maven-plugin` 3.6.0) and writes the JaCoCo report to
`${ai.coverage.dir}` (default `evidence/ai/after/coverage`) instead of `evidence/coverage`.
Without `-Pai-experiment` the build is unchanged and the AI tests are not compiled.

## Reproduction commands

Run from the repository root (Git Bash). Reset the jqwik failure database before each run, as was
done here, so randomized properties don't replay samples from earlier runs:

```
git checkout -- .jqwik-database
```

Baseline (without the profile):

```
mvn clean test
mvn clean test -Dmaven.test.failure.ignore=true      # writes JaCoCo to evidence/coverage (tracked);
                                                     # this experiment copied it to baseline/coverage,
                                                     # then restored evidence/coverage with git checkout
```

Baseline PIT (both fail because the suite is not green):

```
mvn clean test-compile org.pitest:pitest-maven:mutationCoverage
mvn clean test-compile org.pitest:pitest-maven:mutationCoverage -DskipFailingTests=true
```

The original AI candidate on its own:

```
mvn clean test -Pai-experiment -Dtest=CouponPricingAiTest '-Dai.coverage.dir=${project.basedir}/evidence/ai/original-run/coverage'
```

Independent expected-value check:

```
jshell -q evidence/ai/original-run/spec-check.jsh
```

After (baseline suite plus AI tests):

```
mvn clean test -Pai-experiment
mvn clean test -Pai-experiment -Dmaven.test.failure.ignore=true      # JaCoCo -> evidence/ai/after/coverage
```

Mutation comparison (temporarily corrected copy only; never in this working tree). The full steps
are in `mutation-comparison/README.md`. In short: clone commit `1ca7509` to a separate directory,
copy in the uncommitted inputs listed in `mutation-comparison/provenance.txt`, then
`git apply evidence/ai/mutation-comparison/corrected-services.patch`, and run:

```
PIT="-DoutputFormats=HTML,XML,CSV -DfullMutationMatrix=true -DexportLineCoverage=true"
mvn -B clean test-compile org.pitest:pitest-maven:mutationCoverage $PIT                  # BEFORE
mvn -B clean test-compile org.pitest:pitest-maven:mutationCoverage $PIT -Pai-experiment  # AFTER
java evidence/ai/mutation-comparison/analysis/CompareMutants.java <before>/mutations.xml <after>/mutations.xml
```

Result: 31 mutants, 30 killed and 1 survivor (judged equivalent) both before and after, so the AI
tests killed **0 additional mutants**. These scores concern the corrected copy, not the original
services.

## Known variation

`PricingServicePropertyTest` property P6 is seed-dependent, so baseline failure counts vary
between 31 and 32. All other results were stable across the runs recorded here. The saved failing
P6 seed (`-2296464337262305439`) reproduces on the original code and passes on the corrected copy
(`mutation-comparison/p6-seed-check/`). The failure comes from defect D1, not from the test.
