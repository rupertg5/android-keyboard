# Decisions

- Preserve upstream master; develop on development.
- Preserve the unstable application ID to retain development settings and coexist with original FUTO.
- Baseline tag: baseline-v0.1, rollback commit 2e17a9ab7.
- Upstream e9f169b2b introduced scoringPath and a swipe library update. Decoder initialisation crashed on OPPO Find N6 (API 37, ARM64). Reverting both changes restored swipe. Exact internal cause unresolved. Keep libs at be4362cf82022e613cd34ff95d579c8502eaad8e until a replacement is validated.
- Commit 065c279 sets PYTHONUTF8 for locale generation and provides opt-in ARM64-only builds; user confirmed successful build and operation.


- Application labels must reference Android string resources: KeyboardTextsSet derives the resource package from ApplicationInfo.labelRes. Literal labels cause resource ID zero and prevent keyboard loading. Keep development identity scoped to unstable.
