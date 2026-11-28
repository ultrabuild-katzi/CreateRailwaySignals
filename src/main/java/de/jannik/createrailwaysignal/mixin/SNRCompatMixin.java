package de.jannik.createrailwaysignal.mixin;

import de.jannik.createrailwaysignal.compat.SNRCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.railwayteam.railways.fabric.RailwaysImpl", remap = false)
public abstract class SNRCompatMixin {

    @Inject(method = "onInitialize", at = @At("TAIL"), remap = false)
    private void createRailwaySignal$registerSNRTracks(CallbackInfo ci) {
        SNRCompat.registerTracks();
    }
}
