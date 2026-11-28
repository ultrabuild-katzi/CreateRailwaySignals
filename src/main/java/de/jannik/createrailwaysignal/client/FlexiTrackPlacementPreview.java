package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackPlacement;
import de.jannik.createrailwaysignal.flexi.FlexiAngles;
import de.jannik.createrailwaysignal.flexi.FlexiTrackBlock;
import de.jannik.createrailwaysignal.flexi.FlexiTrackItem;
import de.jannik.createrailwaysignal.mixin.PlacementInfoAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameMode;

public final class FlexiTrackPlacementPreview {
    private static final float ALPHA = 0.5f;

    private FlexiTrackPlacementPreview() {
    }

    public static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null
                || client.interactionManager.getCurrentGameMode() == GameMode.SPECTATOR
                || context.consumers() == null || context.matrixStack() == null
                || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return;

        Hand hand = player.getMainHandStack().getItem() instanceof FlexiTrackItem ? Hand.MAIN_HAND : Hand.OFF_HAND;
        ItemStack stack = player.getStackInHand(hand);
        if (!(stack.getItem() instanceof FlexiTrackItem item))
            return;

        BlockState hitState = client.world.getBlockState(hit.getBlockPos());
        boolean connecting = hand == Hand.MAIN_HAND && item.hasGlint(stack);
        if (hand == Hand.MAIN_HAND && (hitState.getBlock() instanceof ITrackBlock || (connecting && player.isSneaking())))
            return;

        ItemPlacementContext placement = new ItemPlacementContext(player, hand, stack, hit);
        if (!placement.canPlace())
            return;
        BlockPos pos = placement.getBlockPos();
        BlockState state = item.getBlock().getPlacementState(placement);
        if (state == null || !state.canPlaceAt(client.world, pos)
                || !client.world.canPlace(state, pos, ShapeContext.absent()))
            return;

        if (connecting) {
            BlockPos connectionPos = hitState.isReplaceable() ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
            TrackPlacement.PlacementInfo info = CreateTrackPlacement.getLastPlacement();
            if (!pos.equals(connectionPos) || !(info instanceof PlacementInfoAccessor access)
                    || !access.createRailwaySignal$isValid() || !pos.equals(access.createRailwaySignal$getPos2()))
                return;
        }

        Vec3d camera = context.camera().getPos();
        var matrices = context.matrixStack();
        FlexiTrackBlock block = (FlexiTrackBlock) item.getBlock();
        BlockState trackState = block.getMaterial().getBlock().getDefaultState();
        BakedModel model = client.getBlockRenderManager().getModel(trackState);
        RenderLayer layer = TexturedRenderLayers.getEntityTranslucentCull();
        VertexConsumer translucent = new AlphaVertexConsumer(context.consumers().getBuffer(layer), ALPHA);
        float angle = FlexiAngles.placementAngle(player);
        int light = WorldRenderer.getLightmapCoordinates(client.world, pos);
        matrices.push();
        try {
            matrices.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            matrices.translate(0.5, 0, 0.5);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            matrices.translate(-0.5, 0, -0.5);
            client.getBlockRenderManager().getModelRenderer().render(client.world, model, trackState, pos,
                    matrices, translucent, false, Random.create(), trackState.getRenderingSeed(pos),
                    OverlayTexture.DEFAULT_UV);
        } finally {
            matrices.pop();
        }
    }

    static final class AlphaVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float alpha;

        AlphaVertexConsumer(VertexConsumer delegate, float alpha) {
            this.delegate = delegate;
            this.alpha = alpha;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            delegate.color(red, green, blue, (int) (alpha * this.alpha));
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            delegate.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            delegate.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            delegate.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }

        @Override
        public void next() {
            delegate.next();
        }

        @Override
        public void fixedColor(int red, int green, int blue, int alpha) {
            delegate.fixedColor(red, green, blue, (int) (alpha * this.alpha));
        }

        @Override
        public void unfixColor() {
            delegate.unfixColor();
        }
    }
}
