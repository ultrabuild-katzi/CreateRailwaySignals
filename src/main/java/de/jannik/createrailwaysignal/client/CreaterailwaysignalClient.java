package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.logistics.depot.EjectorTargetHandler;
import com.simibubi.create.content.trains.track.TrackBlockOutline;
import de.jannik.createrailwaysignal.Createrailwaysignal;
import de.jannik.createrailwaysignal.block.BrSignBlockRenderer;
//import de.jannik.createrailwaysignal.block.CopycatBogeyBlockRenderer;
import de.jannik.createrailwaysignal.block.LightSignalSpeedBlockRenderer;
import de.jannik.createrailwaysignal.block.ModBlocks;
import de.jannik.createrailwaysignal.block.ModBlockEntityTypes;
import de.jannik.createrailwaysignal.block.TrainLightBlockRenderer;
import de.jannik.createrailwaysignal.block.kilometer.ModKilometerContent;
import de.jannik.createrailwaysignal.commands.CameraCommand;
import de.jannik.createrailwaysignal.commands.FindTrainCommand;
import de.jannik.createrailwaysignal.commands.RealismDebugClientCommand;
import de.jannik.createrailwaysignal.commands.TrainSpeedHudCommand;
import de.jannik.createrailwaysignal.config.CameraConfig;
import de.jannik.createrailwaysignal.config.RailwaySignalConfigs;
import de.jannik.createrailwaysignal.item.LightSignalSpeedItem;
import de.jannik.createrailwaysignal.item.TrackCantItem;
import de.jannik.createrailwaysignal.train.FindTrainNetwork;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


public class CreaterailwaysignalClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ModKilometerContent.registerClient();
        FlexiTrackClient.register();
        CameraConfig.load();
        RailwaySignalConfigs.registerClient();
        SignalDirectionOverlay.register();
        BankingSettingsClient.register();
        CameraCommand.register();
        TrainSpeedHudCommand.register();
        FindTrainCommand.register();
        RealismDebugClientCommand.register();
        registerClientEvents();
        HudRenderCallback.EVENT.register(TrainSpeedHud::render);
        HudRenderCallback.EVENT.register(PreciseTrackOverlay::render);
        TrackVisualChunkListener.register();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context ->
                GhostTrackBlockEntities.renderEmbankments(context.matrixStack(), context.consumers()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GhostTrackBlockEntities.clear());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Throttled: ghosts only need occasional pruning, not every tick.
            if (client.player != null && client.player.age % 200 == 0)
                GhostTrackBlockEntities.pruneFarAway(client.player);
        });

        // Register block entity renderers
        BlockEntityRendererFactories.register(ModBlockEntityTypes.LIGHT_SIGNAL_SPEED.get(), LightSignalSpeedBlockRenderer::new);
        BlockEntityRendererFactories.register(ModBlockEntityTypes.TRAIN_LIGHT.get(), TrainLightBlockRenderer::new);
        BlockEntityRendererFactories.register(ModBlockEntityTypes.BR_SIGN.get(), BrSignBlockRenderer::new);

        // Register client receiver to open sign editor
        ClientPlayNetworking.registerGlobalReceiver(Createrailwaysignal.BR_SIGN_OPEN, (client, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            String text = buf.readString(32767);
            int width = buf.readInt();
            client.execute(() -> {
                client.setScreen(new BrSignEditScreen(pos, text, width));
            });
        });

        // Register client receiver for the /findtrain GUI's train list
        ClientPlayNetworking.registerGlobalReceiver(FindTrainNetwork.RESPONSE, (client, handler, buf, responseSender) -> {
            int count = buf.readInt();
            List<FindTrainNetwork.TrainInfo> trains = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                UUID id = buf.readUuid();
                String name = buf.readString(32767);
                int carriageCount = buf.readInt();
                String destination = buf.readString(32767);
                trains.add(new FindTrainNetwork.TrainInfo(id, name, carriageCount, destination));
            }
            client.execute(() -> {
                if (client.currentScreen instanceof FindTrainScreen screen)
                    screen.setTrains(trains);
            });
        });

        // Register client receiver to open the track cant (banking) editor
        ClientPlayNetworking.registerGlobalReceiver(Createrailwaysignal.TRACK_CANT_DATA, (client, handler, buf, responseSender) -> {
            BlockPos ownerPos = buf.readBlockPos();
            BlockPos targetPos = buf.readBlockPos();
            float radius = buf.readFloat();
            float currentCantMm = buf.readFloat();
            int foundSpeedKmh = buf.readInt();
            float autoCantMm = buf.readFloat();
            client.execute(() -> client.setScreen(new TrackCantScreen(ownerPos, targetPos, radius, currentCantMm, foundSpeedKmh, autoCantMm)));
        });

        // Right-clicking a curve with the track cant tool asks the server for its current/auto cant values
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClient)
                return TypedActionResult.pass(player.getStackInHand(hand));
            if (!(player.getStackInHand(hand).getItem() instanceof TrackCantItem))
                return TypedActionResult.pass(player.getStackInHand(hand));

            TrackBlockOutline.BezierPointSelection result = TrackBlockOutline.result;
            if (result == null)
                return TypedActionResult.pass(player.getStackInHand(hand));

            BlockPos ownerPos = result.blockEntity().getPos();
            BlockPos targetPos = result.loc().curveTarget();
            var buf = PacketByteBufs.create();
            buf.writeBlockPos(ownerPos);
            buf.writeBlockPos(targetPos);
            ClientPlayNetworking.send(Createrailwaysignal.TRACK_CANT_OPEN, buf);
            return TypedActionResult.success(player.getStackInHand(hand), true);
        });
    }

    public static void registerClientEvents() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            PlayerEntity player = MinecraftClient.getInstance().player;
            if (player == null)
                return;

            ItemStack heldItemMainhand = player.getMainHandStack();
            if (!ModBlocks.LIGHT_SIGNAL_SPEED.isIn(heldItemMainhand)) {
                LightSignalSpeedItem.currentItem = null;
            } else {
                if (heldItemMainhand != LightSignalSpeedItem.currentItem) {
                    LightSignalSpeedItem.currentSelection = null;
                    LightSignalSpeedItem.currentItem = heldItemMainhand;
                }
                EjectorTargetHandler.drawOutline(LightSignalSpeedItem.currentSelection);
            }
        });
    }
}
