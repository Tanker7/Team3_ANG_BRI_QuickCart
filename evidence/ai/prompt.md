# Experiment instructions (verbatim)

The experiment was run from the instruction below, followed by two amendments the team gave
during the session. All three are reproduced as given.

## 1. Original instruction

> Complete a controlled AI-assisted testing experiment for Part 7 of this QuickCart project. Store all experiment artifacts under ./evidence/ai.
>
> Inspect PROJECT_SPECIFICATION.md, pom.xml, the relevant production classes, and existing tests first. Work on the group project using edu.testing.quickcart classes. Do not accidentally use tests from another assignment involving OrderSubmissionService or InventoryPort.
>
> Do not change production code, overwrite existing tests, weaken assertions, or invent results. Keep unrelated files unchanged.
>
> 1. Create the experiment folder and preserve a baseline
>
> Create ./evidence/ai.
>
> Before adding or changing tests:
> - Record the current Git commit and working-tree changes.
> - Record Java, Maven, and relevant testing-tool versions.
> - Run the existing suite and save the exact command, complete output, exit code, and test counts.
> - Save existing coverage and mutation reports before running anything that could overwrite them.
> - Identify any currently failing tests. Keep these as defect evidence.
> - Explain any test exclusions or existing Maven profiles used for coverage or PIT. Do not silently exclude failures.
> - Do not claim failures predated this experiment unless the baseline run confirms that.
>
> Put baseline artifacts under ./evidence/ai/baseline.
>
> 2. Choose a bounded experiment
>
> Focus on PricingService coupon eligibility, inclusive coupon dates, and interactions with bulk discounts, GOLD discounts, and shipping.
>
> Check whether this area already has an AI experiment. Preserve prior artifacts and identify whether this is a new experiment or an extension.
>
> Use this generation prompt:
> “Using the supplied QuickCart specification and PricingService/model source code, generate a small JUnit 5 test class for coupon eligibility, inclusive coupon validity dates, and interactions with bulk/GOLD discounts and shipping. Derive expected values from the specification. Include boundaries and meaningful assertions. Do not modify production code.”
>
> For the initial generation, use the specification and production source as the generation inputs. Use existing tests afterward for comparison. Since this Cursor session has inspected the repository, describe the experiment as repository-aware; do not claim it was blind to existing tests.
>
> Save:
> - This full experiment instruction in prompt.md.
> - The generation prompt and the exact specification/source context used in generation-context.md.
> - The actual model name if available, date, and known generation settings in experiment-notes.md. Mark unavailable details as unknown.
> - The original generated test code unchanged in original-output.java.txt.
>
> Do not reconstruct or fabricate an earlier AI response. The saved original must be the actual initial candidate produced during this experiment.
>
> 3. Evaluate the original candidate before repairing it
>
> Compile and run the original candidate in isolation from unrelated failing tests where possible. Save the original candidate's results under ./evidence/ai/original-run.
>
> Separate:
> - Compilation or setup errors.
> - Incorrect tests or expected values.
> - Correct tests that expose production defects.
>
> Compare the generated candidate with our existing tests and specification. Identify:
> - What it did well.
> - Any useful cases absent from the baseline suite.
> - Important cases it missed.
> - Redundant or invalid cases.
> - Incorrect or weak assertions.
> - Assumptions not supported by the specification.
>
> Do not call a case “new” just because its method name differs. Check whether the baseline already exercises the same behaviour.
>
> 4. Repair only justified problems
>
> Preserve the original output before making repairs.
>
> If repairs are needed, save the revised source as repaired-output.java.txt and record every meaningful change and its reason in repairs.md. If no repair is needed, say so.
>
> Keep the experiment's executable source under ./evidence/ai/generated-tests, using the correct package directory. Configure a documented, opt-in Maven profile only if needed to compile and discover tests there. Keep the experiment disabled by default and avoid duplicating its tests under src/test/java. Preserve the ordinary build configuration.
>
> 5. Compare before and after
>
> Run the same baseline suite plus the reviewed AI tests using equivalent settings. Save exact commands and output under ./evidence/ai/after.
>
> Compare:
> - Tests and scenarios added.
> - Defects detected, distinguishing already-known defects from newly discovered ones.
> - JaCoCo instruction/line/branch coverage.
> - PIT mutant outcomes, where a valid comparison is possible.
>
> Our earlier JaCoCo report showed 100% coverage. Verify the current baseline. If coverage stays at 100%, report zero improvement and explain whether the AI tests add useful assertions or combinations anyway.
>
> For PIT:
> - Use the same production code, target classes, mutators, and test-selection policy for before/after.
> - PIT needs passing baseline tests. Do not modify production code or make correct defect-revealing tests pass by changing expectations.
> - If failing tests prevent a valid mutation comparison, explain that limitation and report the comparison as unavailable.
> - Identify a previously surviving mutant by class, method, line, and mutator before claiming AI tests killed it.
> - Do not promise or invent a score increase.
> - Treat possible equivalent mutants as requiring a reasoned explanation, not automatically as test weaknesses.
>
> 6. Write the evaluation
>
> Create ./evidence/ai/evaluation.md with:
> - Experiment scope and setup.
> - Baseline evidence.
> - Original candidate findings.
> - Human-review checklist for us to verify.
> - Repairs and reasons.
> - A concise before/after comparison table.
> - What the AI did well.
> - Useful additional cases, if any.
> - Missed, redundant, invalid, or misleading cases.
> - Whether expected values were correct.
> - Coverage and mutation impact, including zero improvement or unavailable comparisons.
> - Whether these tests should be trusted without human review, and why.
> - Limitations of the experiment.
>
> Clearly distinguish Cursor's self-evaluation from review actually performed by us. Do not describe automated checks or your own critique as independent human review.
>
> Create README.md inside ./evidence/ai with artifact locations and exact reproduction commands.
>
> Use straightforward, correct, organized code. Add only necessary comments about non-obvious calculations, properties, or limitations. Avoid AI-attribution boilerplate in source comments; retain AI-use documentation in the evidence files.
>
> Finally summarize files changed, actual results, unresolved problems, and the items we must personally review. Do not commit or push automatically.

## 2. Amendment (after a proposed PIT command was cancelled)

> Cancel this command. Do not delete evidence files or switch branches.
>
> Use a new, uniquely named folder under evidence/ai/baseline and preserve existing results.
>
> Also, -Dmaven.test.failure.ignore=true does not make failing tests valid for PIT. Do not use it as a workaround for PIT’s passing-baseline requirement.
>
> Identify the failing tests first. Keep correct defect-revealing tests unchanged. If a passing subset is used for mutation analysis, explicitly document excluded tests and use the same selection policy for the before/after comparison.
>
> If a valid PIT comparison cannot be completed, record it as unavailable and explain why. Show the revised command before running it.

## 3. Amendment (decision on PIT)

> Record the PricingService before/after PIT comparison as unavailable because the baseline contains failing tests. Do not run the proposed passing-classes-only comparison or overwrite/restore the existing mutation reports.
>
> Continue the AI experiment:
> 1. Preserve the baseline logs and failed PIT attempts, clearly labelled as unsuccessful runs.
> 2. Generate and save the original AI tests, prompt, and relevant source/specification context.
> 3. Run the generated tests and evaluate their assertions, missing cases, redundancy, and defects detected.
> 4. Compare JaCoCo coverage before/after using the same scope and settings. If it remains 100%, report no coverage improvement.
> 5. Explain that no claim about additional mutants killed can be made from this experiment.
> 6. Complete evaluation.md with actual evidence and the mutation-comparison limitation.
>
> Do not change production code or weaken correct tests to make them pass. Keep existing coverage and mutation evidence unchanged.
