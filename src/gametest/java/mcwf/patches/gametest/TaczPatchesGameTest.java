package mcwf.patches.gametest;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Checks the TaCZ patches against the real mods in compat-mods/ (skipped without TaCZ):
 * <ul>
 * <li>{@code TaczStencilStateMixin}: a frame with a scoped rifle at the hip must leave the stencil write mask at 0xFF;</li>
 * <li>{@code TaczNtmHudFovMixin} (only with NTM too): aiming the AWP must still zoom the gun model.</li>
 * </ul>
 */
public class TaczPatchesGameTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("mcwf-patches-gametest");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!FabricLoader.getInstance().isModLoaded("tacz")) {
            LOG.info("[PATCHES-GAMETEST] TaCZ not installed, skipped");
            return;
        }
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getConnection().waitForChunksRender();
            sp.getServer().runCommand("gamemode creative @a");
            ctx.runOnClient(mc -> mc.options.fov().set(70));

            // Stencil state after TaCZ draws a scope at the hip.
            hold(ctx, sp, "tacz:ai_awp", "tacz:scope_mk5hd");
            ctx.takeScreenshot("tacz-scope-hip");
            int mask = ctx.computeOnClient(mc -> GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK));
            LOG.info("[PATCHES-GAMETEST] stencil write mask after a scoped frame: 0x{}", Integer.toHexString(mask));
            check((mask & 0xFF) == 0xFF, "a scoped frame must not leave the stencil write mask at 0x" + Integer.toHexString(mask));
            ctx.getInput().holdKey(aimKey());
            ctx.waitTicks(40);
            ctx.takeScreenshot("tacz-scope-aimed");
            ctx.getInput().releaseKey(aimKey());
            ctx.waitTicks(100);

            // Gun-model zoom when aiming, which NTM's cancelling FOV hook can skip.
            hold(ctx, sp, "tacz:ai_awp", null);
            float idle = hudFov(ctx);
            ctx.getInput().holdKey(aimKey());
            ctx.waitTicks(40);
            float aimed = hudFov(ctx);
            ctx.getInput().releaseKey(aimKey());
            int repairs = ctx.computeOnClient(mc -> mcwf.patches.client.TaczHudFov.repairs());
            LOG.info("[PATCHES-GAMETEST] AWP gun-model FOV {} -> {} aimed; repaired in {} frames (NTM loaded: {})", idle, aimed,
                repairs, FabricLoader.getInstance().isModLoaded("hbm"));
            check(aimed < idle * 0.8F, "aiming the AWP must zoom the gun model in: " + idle + " -> " + aimed);
            LOG.info("[PATCHES-GAMETEST] PASS");
        }
    }

    /** Puts {@code gun} (with the scope attachment {@code scope}, if any) in the player's main hand and waits. */
    private static void hold(ClientGameTestContext ctx, TestSingleplayerContext sp, String gun, String scope) {
        sp.getServer().runOnServer(s -> s.getPlayerList().getPlayers().get(0)
            .setItemInHand(InteractionHand.MAIN_HAND, buildGun(s, gun, scope)));
        ctx.waitTicks(40);
    }

    private static ItemStack buildGun(MinecraftServer server, String gun, String scope) {
        try {
            Class<?> builder = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            Object b = builder.getMethod("create").invoke(null);
            b = builder.getMethod("setId", Identifier.class).invoke(b, Identifier.parse(gun));
            b = builder.getMethod("setAmmoCount", int.class).invoke(b, 1);
            if (scope != null) {
                Class<?> type = Class.forName("com.tacz.guns.api.item.attachment.AttachmentType");
                b = builder.getMethod("putAttachment", type, Identifier.class)
                    .invoke(b, type.getField("SCOPE").get(null), Identifier.parse(scope));
            }
            return (ItemStack) builder.getMethod("forceBuild", HolderLookup.Provider.class).invoke(b, server.registryAccess());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not build TaCZ gun " + gun + " with " + scope, e);
        }
    }

    private static KeyMapping aimKey() {
        try {
            return (KeyMapping) Class.forName("com.tacz.guns.client.input.AimKey").getField("AIM_KEY").get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** The settled HUD (gun model) FOV, read off the camera after a few frames. */
    private static float hudFov(ClientGameTestContext ctx) {
        ctx.waitTicks(10);
        return ctx.computeOnClient(mc -> {
            Camera cam = mc.gameRenderer.mainCamera();
            try {
                Field hud = Camera.class.getDeclaredField("hudFov");
                hud.setAccessible(true);
                return hud.getFloat(cam);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private static void check(boolean ok, String msg) {
        if (!ok) {
            throw new AssertionError(msg);
        }
    }
}
