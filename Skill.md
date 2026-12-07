---
name: clean-architecture-mvvm
description: Use this skill when creating new features, restructuring packages, or generating code following Clean Architecture and MVVM patterns.
---

# Rules and Standards
1. **Clean Architecture**: Strictly separate code into `core`, `data`, `domain`, and `presentation`.
2. **MVVM Pattern**: UI observes state from `ViewModel` via `StateFlow` / Compose state.
3. **Dependency Inversion**: Domain layer contains interfaces; Data layer implements them.

# Steps to Follow
1. **Presentation**: Create the `Screen` and `ViewModel` in `presentation/<feature>/`.
2. **Domain**: Define the feature repository interface in `domain/repo/<feature>/`.
3. **Data**: Implement the repository in `data/impls/<feature>/`.

# Example Code Structure