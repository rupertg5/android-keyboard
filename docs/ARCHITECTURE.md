# Architecture

Existing FUTO Android application: Kotlin/Java, Jetpack Compose, native C++ via CMake/NDK. Swipe inference uses the bundled futo-swipe AAR and model assets in java/assets/futo-swipe. Development package: org.futo.inputmethod.latin.unstable.

Proposed extensions (not implemented): configurable keyboard presentation, contextual prediction experiments, and a separate read-only Mandarin learning panel. Translation model, inference location, privacy controls and update cadence remain design decisions. Password and other sensitive input must not be sent to translation services.
