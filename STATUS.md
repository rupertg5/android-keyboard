# Status — 2026-12-09

Validated by user: baseline compilation, installation alongside FUTO, normal typing, swipe after rollback, and subsequent build configuration changes (065c279).

Outstanding: distinct development name/icon, detailed prediction and layout design, Mandarin panel. Exact native swipe failure cause unresolved. No automated regression suite has been established.


### Identity milestone — 2026-12-09
Keyboard Lab name and icon implemented in unstable variant. User confirmed corrected build works on device. Literal application label caused keyboard layout loading failure because KeyboardTextsSet requires a resource-backed label; corrected in 58375f1. No automated regression tests yet.

### Mandarin panel v0.3.1
Prototype c10513ab: user reports working very well on device. Separate three-row annotation panel, twenty offline entries, language-dependent order and temporary collapse toggle. Detailed folded/unfolded and Mandarin-specific test results not separately recorded. Full dictionary, persistent toggle and candidate alignment remain outstanding.
