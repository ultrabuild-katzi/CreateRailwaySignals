package de.jannik.createrailwaysignal.mixin;

import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Steam 'n' Rails force-runs a mixin audit in development environments. The audit class-loads Porting Lib's
 * GeometryLoaderManager before the OBJ loader registers, leaving Create's OBJ track models (curve rails/ties) empty.
 */
@Pseudo
@Mixin(targets = "com.railwayteam.railways.Railways", remap = false)
public abstract class SNRDevAuditMixin {

    @Redirect(method = "init", at = @At(value = "INVOKE",
            target = "Lorg/spongepowered/asm/mixin/MixinEnvironment;audit()V"), remap = false, require = 0)
    private static void createRailwaySignal$skipDevAudit(MixinEnvironment environment) {
    }
}
