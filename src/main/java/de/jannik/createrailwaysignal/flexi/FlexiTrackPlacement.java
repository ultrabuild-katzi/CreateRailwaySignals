package de.jannik.createrailwaysignal.flexi;

import com.simibubi.create.AllTags;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackPlacement.PlacementInfo;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import com.simibubi.create.infrastructure.config.AllConfigs;
import de.jannik.createrailwaysignal.compat.SNRCompat;
import de.jannik.createrailwaysignal.mixin.PlacementInfoAccessor;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Connection logic used instead of Create's when either end is a flexi track: always a single
 * Bezier curve between the two track ends, without Create's 45° snapping and straight extensions.
 */
public final class FlexiTrackPlacement {

    private static final double MIN_RADIUS = 3.0;
    private static final double MIN_AXIS_ALIGNMENT = 0.1;
    private static final double MAX_TURN_DEGREES = 90.5;

    private FlexiTrackPlacement() {
    }

    /**
     * @return the placement result, or {@code null} if Create's own logic should handle this connection
     */
    public static PlacementInfo tryConnect(World level, PlayerEntity player, BlockPos pos2, BlockState state2,
                                           ItemStack stack) {
        NbtCompound itemTag = stack.getNbt();
        if (itemTag == null || !itemTag.contains("ConnectingFrom"))
            return null;
        NbtCompound selection = itemTag.getCompound("ConnectingFrom");
        BlockPos pos1 = NbtHelper.toBlockPos(selection.getCompound("Pos"));
        BlockState state1 = level.getBlockState(pos1);
        boolean flexi1 = state1.getBlock() instanceof FlexiTrackBlock;
        boolean flexi2 = state2.getBlock() instanceof FlexiTrackBlock;
        if (!flexi1 && !flexi2)
            return null;
        if (!(state2.getBlock() instanceof ITrackBlock track2))
            return null;

        PlacementInfo info = new PlacementInfo(TrackMaterial.fromItem(stack.getItem()));
        PlacementInfoAccessor access = (PlacementInfoAccessor) info;
        boolean placing = !(level.getBlockState(pos2).getBlock() instanceof ITrackBlock);
        float placedAngle = FlexiAngles.placementAngle(player);
        Vec3d lookVec = player.getRotationVector();

        Vec3d center1 = Vec3d.ofBottomCenter(pos1);
        Vec3d center2 = Vec3d.ofBottomCenter(pos2);
        Vec3d chord = center2.subtract(center1);

        Vec3d axis2 = flexi2 && placing ? FlexiAngles.axis(placedAngle)
                : track2.getNearestTrackAxis(level, pos2, state2, lookVec).getFirst();
        if (axis2.dotProduct(chord) > 0)
            axis2 = axis2.multiply(-1);
        Vec3d normal2 = track2.getUpNormal(level, pos2, state2).normalize();
        Vec3d end2 = flexi2 ? center2 : track2.getCurveStart(level, pos2, state2, axis2);

        Vec3d axis1;
        Vec3d normal1;
        Vec3d end1;
        if (state1.getBlock() instanceof ITrackBlock track1) {
            axis1 = flexi1 ? track1.getTrackAxes(level, pos1, state1).get(0)
                    : VecHelper.readNBT(selection.getList("Axis", 6));
            if (axis1.dotProduct(chord) < 0)
                axis1 = axis1.multiply(-1);
            normal1 = track1.getUpNormal(level, pos1, state1).normalize();
            end1 = flexi1 ? center1 : track1.getCurveStart(level, pos1, state1, axis1);
        } else {
            axis1 = chord.normalize();
            normal1 = new Vec3d(0, 1, 0);
            end1 = center1;
        }

        access.createRailwaySignal$setPos1(pos1);
        access.createRailwaySignal$setPos2(pos2);
        access.createRailwaySignal$setEnd1(end1);
        access.createRailwaySignal$setEnd2(end2);
        access.createRailwaySignal$setAxis1(axis1);
        access.createRailwaySignal$setAxis2(axis2);
        access.createRailwaySignal$setNormal1(normal1);
        access.createRailwaySignal$setNormal2(normal2);

        if (pos1.equals(pos2))
            return info.withMessage("second_point");
        int maxLength = AllConfigs.server().trains.maxTrackPlacementLength.get();
        if (pos1.getSquaredDistance(pos2) > maxLength * maxLength)
            return info.withMessage("too_far");
        if (!(state1.getBlock() instanceof ITrackBlock) || !state1.contains(TrackBlock.HAS_BE))
            return info.withMessage("original_missing");
        if (isTilted(level, pos1) || isTilted(level, pos2))
            return info.withMessage("turn_start");
        if (!isUp(normal1) || !isUp(normal2) || Math.abs(axis1.y) > 1.0e-6 || Math.abs(axis2.y) > 1.0e-6)
            return info.withMessage("slope_turn");

        Vec3d normedAxis1 = axis1.normalize();
        Vec3d normedAxis2 = axis2.normalize();
        BezierConnection curve = new BezierConnection(Couple.create(pos1, pos2), Couple.create(end1, end2),
                Couple.create(normedAxis1, normedAxis2), Couple.create(normal1, normal2), true, false,
                TrackMaterial.fromItem(stack.getItem()));
        access.createRailwaySignal$setCurve(curve);

        Vec3d delta = end2.subtract(end1);
        Vec3d horizontal = new Vec3d(delta.x, 0, delta.z);
        double horizontalLength = horizontal.length();
        if (horizontalLength < 1.0e-6)
            return info.withMessage("too_steep");
        double ascend = Math.abs(delta.y);
        if (ascend > 1.0e-6 && horizontalLength < ascend * (ascend < 4 ? 4 : 3))
            return info.withMessage("too_steep");

        Vec3d direction = horizontal.multiply(1 / horizontalLength);
        if (normedAxis1.dotProduct(direction) < MIN_AXIS_ALIGNMENT
                || normedAxis2.dotProduct(direction.multiply(-1)) < MIN_AXIS_ALIGNMENT)
            return info.withMessage("too_sharp");
        double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, normedAxis1.dotProduct(normedAxis2.multiply(-1))))));
        if (turn > MAX_TURN_DEGREES)
            return info.withMessage("turn_90");
        if (minRadius(curve) < MIN_RADIUS * SNRCompat.curveRadiusScale(curve.getMaterial()))
            return info.withMessage("too_sharp");

        BlockState existing2 = level.getBlockState(pos2);
        if (placing && !existing2.isReplaceable())
            return info;

        boolean alreadyConnected = level.getBlockEntity(pos1) instanceof TrackBlockEntity tbe
                && tbe.getConnections().containsKey(pos2);
        info.requiredTracks = (alreadyConnected ? 0 : curve.getTrackItemCost()) + (placing ? 1 : 0);
        info.hasRequiredTracks = true;
        access.createRailwaySignal$setValid(true);

        if (!player.isCreative() && countItems(player, stack) < info.requiredTracks) {
            access.createRailwaySignal$setValid(false);
            info.hasRequiredTracks = false;
            return info.withMessage("not_enough_tracks");
        }

        if (level.isClient)
            return info;

        if (placing) {
            level.setBlockState(pos2, ProperWaterloggedBlock.withWater(level, state2.with(TrackBlock.HAS_BE, true), pos2), 3);
            if (level.getBlockEntity(pos2) instanceof FlexiTrackBlockEntity flexiBE)
                flexiBE.setAngle(placedAngle);
        } else {
            ensureBlockEntity(level, pos2);
        }
        ensureBlockEntity(level, pos1);

        if (level.getBlockEntity(pos1) instanceof TrackBlockEntity tbe1
                && level.getBlockEntity(pos2) instanceof TrackBlockEntity tbe2) {
            tbe1.addConnection(curve);
            tbe2.addConnection(curve.secondary());
        }

        if (!player.isCreative())
            consumeItems(player, stack, info.requiredTracks);
        return info;
    }

    private static boolean isUp(Vec3d normal) {
        return normal.y > 0.999;
    }

    private static boolean isTilted(World level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TrackBlockEntity tbe && tbe.isTilted();
    }

    private static void ensureBlockEntity(World level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.contains(TrackBlock.HAS_BE) && !state.get(TrackBlock.HAS_BE))
            level.setBlockState(pos, state.with(TrackBlock.HAS_BE, true), 3);
    }

    private static double minRadius(BezierConnection curve) {
        int samples = Math.max(16, curve.getSegmentCount() * 2);
        double min = Double.POSITIVE_INFINITY;
        Vec3d a = flat(curve.getPosition(0));
        Vec3d b = flat(curve.getPosition(1.0 / samples));
        for (int i = 2; i <= samples; i++) {
            Vec3d c = flat(curve.getPosition((double) i / samples));
            double area = b.subtract(a).crossProduct(c.subtract(a)).length() / 2;
            if (area > 1.0e-9)
                min = Math.min(min, a.distanceTo(b) * b.distanceTo(c) * c.distanceTo(a) / (4 * area));
            a = b;
            b = c;
        }
        return min;
    }

    private static Vec3d flat(Vec3d v) {
        return new Vec3d(v.x, 0, v.z);
    }

    private static List<ItemStack> trackStacks(PlayerEntity player, ItemStack stack) {
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < inventory.main.size(); i++)
            if (i != inventory.selectedSlot)
                stacks.add(inventory.main.get(i));
        stacks.add(inventory.offHand.get(0));
        stacks.add(inventory.main.get(inventory.selectedSlot));
        stacks.removeIf(s -> !AllTags.AllBlockTags.TRACKS.matches(s) || !s.isOf(stack.getItem()));
        return stacks;
    }

    private static int countItems(PlayerEntity player, ItemStack stack) {
        int count = 0;
        for (ItemStack s : trackStacks(player, stack))
            count += s.getCount();
        return count;
    }

    private static void consumeItems(PlayerEntity player, ItemStack stack, int amount) {
        for (ItemStack s : trackStacks(player, stack)) {
            if (amount <= 0)
                return;
            int take = Math.min(amount, s.getCount());
            s.decrement(take);
            amount -= take;
        }
    }
}
