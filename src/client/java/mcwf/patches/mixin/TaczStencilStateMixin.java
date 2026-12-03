package mcwf.patches.mixin;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TaCZ draws a first-person scope (at the hip or aimed) through stencil pipelines, setting the GL stencil state by hand
 * in {@code LegacyRenderSystem.applyDeferredStencilState}. When the next, ordinary pipeline comes along it only turns
 * the stencil test off and leaves the rest behind, notably {@code glStencilMask(0)}. Vanilla 26.2 never touches stencil
 * state, so that mask survives into the next frame, where Voxy clears its own depth/stencil buffer
 * ({@code glClearNamedFramebufferfi}, which honours the stencil write mask) before drawing far terrain: the clear
 * silently does nothing, stale stencil values block the LODs, and an outline of where nearby terrain used to be stays
 * undrawn for as long as a scoped gun is in hand. Restore GL's default stencil state when TaCZ leaves its scope state.
 * {@code @Pseudo}: no compile dependency, and {@link mcwf.patches.mixin.PatchesMixinPlugin} only applies this when TaCZ is loaded.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.compat.LegacyRenderSystem")
public abstract class TaczStencilStateMixin {
    @Unique
    private static boolean mcwf$stencilDirty;

    @Inject(method = "applyDeferredStencilState",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glEnable(I)V"), require = 0)
    private static void mcwf$markStencilDirty(CallbackInfo ci) {
        mcwf$stencilDirty = true;
    }

    @Inject(method = "applyDeferredStencilState",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glDisable(I)V", shift = At.Shift.AFTER), require = 0)
    private static void mcwf$restoreStencilState(CallbackInfo ci) {
        if (mcwf$stencilDirty) {
            mcwf$stencilDirty = false;
            GL11.glStencilMask(0xFF);
            GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 0xFF);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        }
    }
}
