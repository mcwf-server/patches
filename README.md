# MCWF Patches

A small Fabric 26.2 mod with client-side fixes for clashes between other mods in the MCWF pack. Each fix applies only
when the mods it concerns are installed (`PatchesMixinPlugin`), and none of them has a compile dependency on those mods
(`@Pseudo` mixins and reflection), so the jar is safe to install in any 26.2 instance.

| Patch | Mods | Problem | Fix | Remove when |
|---|---|---|---|---|
| `TaczStencilStateMixin` | TaCZ Refabricated + Voxy | TaCZ's scope stencil passes (`LegacyRenderSystem.applyDeferredStencilState`) leave `glStencilMask(0)` behind, and vanilla 26.2 never resets stencil state. Voxy's next-frame stencil clear then does nothing, so its far terrain has holes (an outline of where nearby terrain was) while a scoped gun is held. | Restores GL's default stencil state when TaCZ leaves its scope pipelines. | TaCZ restores stencil state itself. |
| `TaczNtmHudFovMixin` + `TaczHudFov` | TaCZ + NTM (HBM) | NTM's `com.hbm.mixin.MixinCamera` cancels `Camera.calculateHudFov`; depending on mixin order, TaCZ's hook on it never runs and the scoped gun model does not zoom. | Wraps the call in `Camera.update` and re-posts TaCZ's FOV event only when TaCZ's hook did not run. | NTM uses `@ModifyReturnValue` instead of cancelling. |
| `PalAdjustmentModifierMixin` | TaCZ + PlayerAnimationLib | TaCZ starts third-person gun animations inside `HumanoidModel.setupAnim`, so PlayerAnimationLib's `AdjustmentModifier` can render a freshly created player (one joining, or everyone re-sent after a respawn) before its frame data is set, and crash the client. | Fills in a neutral frame. | PlayerAnimationLib handles a missing frame. |

## Build & test

Enter `devenv shell` (JDK 25, native libraries, Xvfb), then:

```
./gradlew build                 # build/libs/mcwf-patches-fabric-26.2-<version>.jar
./gradlew runClientGameTest     # TaczPatchesGameTest; put the patched mods' jars in compat-mods/ first
```

For the gametest, `compat-mods/` needs TaCZ Refabricated, ForgeConfigAPIPort and PlayerAnimationLib (add NTM and
Crankshaft to cover the NTM patch). Without TaCZ the test skips. To run it headless and muted:

```
Xvfb :99 -screen 0 1920x1080x24 -nolisten tcp & DISPLAY=:99 ALSOFT_DRIVERS=null ./gradlew runClientGameTest
```
