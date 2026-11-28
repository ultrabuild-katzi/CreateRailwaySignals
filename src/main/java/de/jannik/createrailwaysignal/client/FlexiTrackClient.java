package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.track.TrackVisual;
import de.jannik.createrailwaysignal.flexi.FlexiAngles;
import de.jannik.createrailwaysignal.flexi.FlexiTrackContent;
import de.jannik.createrailwaysignal.flexi.FlexiTrackItem;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class FlexiTrackClient {

    private static KeyBinding lockKey;

    private FlexiTrackClient() {
    }

    public static void register() {
        for (var type : FlexiTrackContent.getBlockEntityTypes()) {
            BlockEntityRendererFactories.register(type, FlexiTrackRenderer::new);
            SimpleBlockEntityVisualizer.builder(type)
                    .factory(TrackVisual::new)
                    .neverSkipVanillaRender()
                    .apply();
        }

        lockKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.createrailwaysignal.flexi_track_lock",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.createrailwaysignal"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (lockKey.wasPressed()) {
                PlayerEntity player = client.player;
                if (player == null || !isHoldingFlexi(player))
                    continue;
                if (FlexiAngles.getLocked(player.getUuid()) != null)
                    setLocked(player, null);
                else
                    setLocked(player, FlexiAngles.lookAngle(player));
            }
        });
        HudRenderCallback.EVENT.register(FlexiTrackClient::renderHud);
        WorldRenderEvents.AFTER_ENTITIES.register(FlexiTrackPlacementPreview::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (client.player != null)
                FlexiAngles.setLocked(client.player.getUuid(), null);
        });
    }

    /**
     * Alt + scroll changes the locked angle by 1°, Alt + Shift + scroll by 15°.
     */
    public static boolean onScroll(double amount) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.currentScreen != null || amount == 0 || !Screen.hasAltDown()
                || !isHoldingFlexi(player))
            return false;

        Float locked = FlexiAngles.getLocked(player.getUuid());
        float base = locked != null ? locked : FlexiAngles.lookAngle(player);
        float step = Screen.hasShiftDown() ? 15 : 1;
        setLocked(player, base + (float) Math.signum(amount) * step);
        return true;
    }

    private static void setLocked(PlayerEntity player, Float angle) {
        FlexiAngles.setLocked(player.getUuid(), angle);
        Float stored = FlexiAngles.getLocked(player.getUuid());
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(stored != null);
        buf.writeFloat(stored != null ? stored : 0);
        ClientPlayNetworking.send(FlexiTrackContent.ANGLE_PACKET, buf);
    }

    private static boolean isHoldingFlexi(PlayerEntity player) {
        return player.getMainHandStack().getItem() instanceof FlexiTrackItem
                || player.getOffHandStack().getItem() instanceof FlexiTrackItem;
    }

    private static void renderHud(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.options.hudHidden || !isHoldingFlexi(player))
            return;

        Float locked = FlexiAngles.getLocked(player.getUuid());
        float angle = locked != null ? locked : FlexiAngles.lookAngle(player);
        Text text = Text.translatable(locked != null
                        ? "createrailwaysignal.flexi_track.hud.locked"
                        : "createrailwaysignal.flexi_track.hud.free",
                String.format(Locale.ROOT, "%.0f°", angle));
        int x = context.getScaledWindowWidth() / 2 + 98;
        int y = context.getScaledWindowHeight() - 14;
        context.drawTextWithShadow(client.textRenderer, text, x, y, locked != null ? 0xFFD35F : 0xFFFFFF);
    }
}
