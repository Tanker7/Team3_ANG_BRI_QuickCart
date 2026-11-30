# Experiment notes

| Item | Value |
|---|---|
| Date | 2026-11-29 |
| Tool | Claude Code CLI (Anthropic). **Not Cursor**: the instruction refers to "this Cursor session", but the experiment was actually run in Claude Code. |
| Model | Claude Opus 5.5, model ID `claude-opus-5-5` (as reported by the session environment) |
| Temperature / top-p / max tokens | Unknown (not exposed to the session) |
| Reasoning or effort settings | Unknown |
| Number of generation attempts | 1. The first candidate was saved unchanged; nothing was regenerated, selected or cherry-picked. |
| Original output integrity | SHA-256 of `original-output.java.txt`: `28c9fd430ba26fc645e36856af8742161570bff07ea1a8b26f17456c0ef40b28` (also in `original-output.sha256`). The executable copy in `generated-tests/` had the same hash when it was created, and no repair was made, so the two files are still identical. |
| Repository state | Commit `1ca7509e2e0e5d3c15eea226535d4733247631a6`, branch `angelina`, plus uncommitted work (see `baseline/git-state.txt`) |

## How the generation was done

- **Generation inputs:** the generation prompt plus `PROJECT_SPECIFICATION.md`, `PricingService.java` and the five model classes, exactly as reproduced in `generation-context.md`.
- **Repository-aware, not blind.** Earlier in the same session, the same model had:
  - read the first ~60 lines of `PricingServiceTest.java` (helpers and the style of the class comment) and the header of `OrderServiceIntegrationTest.java`;
  - written the Part 6 jqwik property tests (`PricingServicePropertyTest`, `InMemoryInventoryPropertyTest`, `OrderServicePropertyTest`), which are part of this experiment's baseline.
  
  The full `PricingServiceTest.java` was read only after generation, for the comparison.
- **The seeded defects were visible to the generator.** `PricingService.java` contains comments like `// seeded boundary defect` and `// seeded inclusivity defect`, and the model had already found these defects in Part 6. When the generated tests reveal those defects, that is weak evidence of independent test design.
- **The same model generated and evaluated the tests.** All critique in `self-evaluation.md` is the model's self-evaluation plus automated checks. None of it is independent human review; the team's own human review is in `human-evaluation.md`.
