package de.jannik.createrailwaysignal.mixin;

import com.simibubi.create.content.trains.track.TrackPlacement;
import de.jannik.createrailwaysignal.flexi.FlexiTrackPlacement;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TrackPlacement.class, remap = false)
public abstract class FlexiTrackPlacementMixin {

    @Inject(method = "tryConnect", at = @At("HEAD"), cancellable = true, remap = false)
    private static void createRailwaySignal$flexiConnect(World level, PlayerEntity player, BlockPos pos2,
                                                        BlockState state2, ItemStack stack, boolean girder,
                                                        boolean maximiseTurn,
                                                        CallbackInfoReturnable<TrackPlacement.PlacementInfo> cir) {
        TrackPlacement.PlacementInfo info = FlexiTrackPlacement.tryConnect(level, player, pos2, state2, stack);
        if (info != null)
            cir.setReturnValue(info);
    }
}
