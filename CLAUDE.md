# CLAUDE.md

A Fabric 26.2 mod (`mcwf_patches`) holding fixes for clashes between *other* mods in the MCWF pack. Fixes that concern
MCHeli belong in the MCHeli repo (`../MCHeli-26.2-fabric`), not here. `README.md` lists every patch, what it fixes and
when it can be removed: keep that table in sync.

- Every patch must be optional: name the mixin with the prefix `PatchesMixinPlugin` keys on (`Tacz`, `TaczNtm`, `Pal`,
  or add a new one), target other mods with `@Pseudo` and strings, and reach them by reflection. No compile dependency.
- Client-only code goes in `src/client` (Loom `splitEnvironmentSourceSets`). Minecraft 26.x is unobfuscated; Loom does
  not remap (plain `implementation` and `jar`).
- Run Gradle inside `devenv shell` (it needs JDK 25). Client gametests: put the patched mods' jars in `compat-mods/`,
  run on a hidden Xvfb display with `ALSOFT_DRIVERS=null` (muted), see `README.md`.
- Commit at logical checkpoints after the build or test is verified. Do not add `Co-Authored-By` or any other AI
  attribution to commit messages.
