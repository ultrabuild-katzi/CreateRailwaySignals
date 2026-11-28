package de.jannik.createrailwaysignal.mixin;

import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.track.TrackPropagator;
import de.jannik.createrailwaysignal.flexi.FlexiTrackBlock;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An unconnected flexi track has no graph locations; Create would crash creating a null start node
 * (e.g. when a neighbouring track is removed and onRailAdded runs on adjacent blocks).
 */
@Mixin(value = TrackPropagator.class, remap = false)
public abstract class FlexiTrackPropagatorMixin {

    @Inject(method = "onRailAdded", at = @At("HEAD"), cancellable = true, remap = false)
    private static void createRailwaySignal$skipUnconnectedFlexi(WorldAccess reader, BlockPos pos, BlockState state,
                                                                CallbackInfoReturnable<TrackGraph> cir) {
        if (state.getBlock() instanceof FlexiTrackBlock && !FlexiTrackBlock.hasConnections(reader, pos))
            cir.setReturnValue(null);
    }
}
