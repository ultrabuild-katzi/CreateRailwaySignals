package de.jannik.createrailwaysignal.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.trains.track.TrackPlacement;
import de.jannik.createrailwaysignal.client.CreateTrackPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TrackPlacement.class, remap = false)
public abstract class TrackPlacementMixin {

    @Inject(method = "clientTick", at = @At("HEAD"), remap = false)
    private static void createRailwaySignal$clearPlacement(CallbackInfo ci) {
        CreateTrackPlacement.setLastPlacement(null);
    }

    @ModifyExpressionValue(
            method = "clientTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/trains/track/TrackPlacement;tryConnect(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/item/ItemStack;ZZ)Lcom/simibubi/create/content/trains/track/TrackPlacement$PlacementInfo;",
                    ordinal = 0,
                    remap = true
            ),
            remap = true,
            require = 0
    )
    private static TrackPlacement.PlacementInfo createRailwaySignal$capturePlacement(TrackPlacement.PlacementInfo placement) {
        CreateTrackPlacement.setLastPlacement(placement);
        return placement;
    }
}
