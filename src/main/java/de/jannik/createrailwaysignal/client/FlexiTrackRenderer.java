package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.content.trains.track.TrackRenderer;
import de.jannik.createrailwaysignal.flexi.FlexiTrackBlockEntity;
import de.jannik.createrailwaysignal.flexi.FlexiTrackBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/**
 * Renders Create's curves (via {@link TrackRenderer}) plus a rotated straight track piece
 * so an unconnected or end-of-line flexi track is visible at its exact angle.
 */
public class FlexiTrackRenderer extends TrackRenderer {

    public FlexiTrackRenderer(BlockEntityRendererFactory.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(TrackBlockEntity be, float partialTicks, MatrixStack ms, VertexConsumerProvider buffer,
                              int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        if (!(be instanceof FlexiTrackBlockEntity flexi) || be.getConnections().size() >= 2)
            return;

        renderTrack((FlexiTrackBlock) be.getCachedState().getBlock(), flexi.getAngle(), ms, buffer, light, overlay);
    }

    static void renderTrack(FlexiTrackBlock block, float angle, MatrixStack matrices,
                            VertexConsumerProvider buffers, int light, int overlay) {
        matrices.push();
        try {
            matrices.translate(0.5, 0, 0.5);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(angle));
            matrices.translate(-0.5, 0, -0.5);
            MinecraftClient.getInstance().getBlockRenderManager().renderBlockAsEntity(
                    block.getMaterial().getBlock().getDefaultState(), matrices, buffers, light, overlay);
        } finally {
            matrices.pop();
        }
    }

    @Override
    public boolean rendersOutsideBoundingBox(TrackBlockEntity blockEntity) {
        return true;
    }
}
