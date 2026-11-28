package de.jannik.createrailwaysignal.mixin;

import de.jannik.createrailwaysignal.client.FlexiTrackClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseScrollMixin {

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void createRailwaySignal$flexiAngleScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (FlexiTrackClient.onScroll(vertical))
            ci.cancel();
    }
}
