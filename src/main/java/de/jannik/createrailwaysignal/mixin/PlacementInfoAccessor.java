package de.jannik.createrailwaysignal.mixin;

import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackPlacement;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = TrackPlacement.PlacementInfo.class, remap = false)
public interface PlacementInfoAccessor {

    @Accessor("curve")
    BezierConnection createRailwaySignal$getCurve();

    @Accessor("end1")
    Vec3d createRailwaySignal$getEnd1();

    @Accessor("end2")
    Vec3d createRailwaySignal$getEnd2();

    @Accessor("axis1")
    Vec3d createRailwaySignal$getAxis1();

    @Accessor("curve")
    void createRailwaySignal$setCurve(BezierConnection curve);

    @Accessor("valid")
    void createRailwaySignal$setValid(boolean valid);

    @Accessor("valid")
    boolean createRailwaySignal$isValid();

    @Accessor("end1")
    void createRailwaySignal$setEnd1(Vec3d end1);

    @Accessor("end2")
    void createRailwaySignal$setEnd2(Vec3d end2);

    @Accessor("normal1")
    void createRailwaySignal$setNormal1(Vec3d normal1);

    @Accessor("normal2")
    void createRailwaySignal$setNormal2(Vec3d normal2);

    @Accessor("axis1")
    void createRailwaySignal$setAxis1(Vec3d axis1);

    @Accessor("axis2")
    void createRailwaySignal$setAxis2(Vec3d axis2);

    @Accessor("pos1")
    void createRailwaySignal$setPos1(BlockPos pos1);

    @Accessor("pos2")
    void createRailwaySignal$setPos2(BlockPos pos2);

    @Accessor("pos2")
    BlockPos createRailwaySignal$getPos2();
}
