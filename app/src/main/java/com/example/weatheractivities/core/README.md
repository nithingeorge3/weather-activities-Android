# Shared technical utilities

Add small utilities here only when multiple features need them. Keep business
rules, scoring constants, UI state, DTOs and dependency construction in their
own packages. Domain must not depend on Android-specific helpers in this package.
No shared utility is currently needed or implemented.
