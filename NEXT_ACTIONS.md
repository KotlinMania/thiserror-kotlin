# Immediate Actions - High-Value Files

Based on AST analysis, here are the concrete next steps.

## Summary

- **Files Present:** 4/6 (66.7%)
- **Function parity:** 7/12 matched (target 7) — 58.3%
- **Class/type parity:** 7/9 matched (target 7) — 77.8%
- **Combined symbol parity:** 14/21 matched (target 14) — 66.7%
- **Average inline-code cosine:** 0.13 (function body across 4 matched files)
- **Average documentation cosine:** 0.00 (doc text across 4 matched files)
- **Cheat-zeroed Files:** 0
- **Critical Issues:** 4 files with <0.60 function similarity
- **Needs Review:** 0 files with 0.60-0.84 function similarity
- **Excellent:** 0 files with >=0.85 function similarity

## Priority 1: Fix Incomplete High-Dependency Files

No incomplete high-dependency files detected.

## Priority 2: Port Missing High-Value Files

Critical missing files (>10 dependencies):

No missing high-value files detected.

## Detailed Work Items

Every matched file is listed below with function and type symbol parity.

### 1. var

- **Target:** `variable.Var`
- **Similarity:** 0.08
- **Dependents:** 1
- **Priority Score:** 1000209.2
- **Functions:** 1/1 matched
- **Missing functions:** _none_
- **Types:** 1/1 matched
- **Missing types:** _none_

### 2. display

- **Target:** `display.Display`
- **Similarity:** 0.07
- **Dependents:** 0
- **Priority Score:** 40909.3
- **Functions:** 3/5 matched (target 3)
- **Missing functions:** `as_display`, `fmt`
- **Types:** 2/4 matched (target 2)
- **Missing types:** `Target`, `Placeholder`

### 3. aserror

- **Target:** `aserror.Aserror`
- **Similarity:** 0.00
- **Dependents:** 0
- **Priority Score:** 30710.0
- **Functions:** 2/5 matched (target 2)
- **Missing functions:** `as_dyn_error`, `as_dyn_error`, `as_dyn_error`
- **Types:** 2/2 matched
- **Missing types:** _none_

### 4. provide

- **Target:** `provide.Provide`
- **Similarity:** 0.36
- **Dependents:** 0
- **Priority Score:** 306.4
- **Functions:** 1/1 matched
- **Missing functions:** _none_
- **Types:** 2/2 matched
- **Missing types:** _none_

## Success Criteria

For each file to be considered "complete":
- **Similarity ≥ 0.85** (Excellent threshold)
- All public APIs ported
- All tests ported
- Documentation ported
- port-lint header present

## Reexport / Wiring Modules

These files match `reexport_modules` patterns in `.ast_distance_config.json`. They are filtered out of
normal priority and missing-file ladders because they are wiring
modules, not direct logic ports. Consult them for call-site routing;
do not treat them as the next implementation target by default.

### Missing

| Source | Expected target | Deps | Source path | Expected path |
|--------|-----------------|------|-------------|---------------|
| `lib` | `Lib` | 0 | `lib.rs` | `Lib.kt` |

