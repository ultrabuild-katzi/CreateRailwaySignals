package de.jannik.createrailwaysignal.flexi;

import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public class FlexiTrackBlockEntity extends TrackBlockEntity {

    private float angle;

    public FlexiTrackBlockEntity(BlockPos pos, BlockState state) {
        super(((FlexiTrackBlock) state.getBlock()).getBlockEntityType(), pos, state);
    }

    public float getAngle() {
        return angle;
    }

    public void setAngle(float angle) {
        this.angle = FlexiAngles.normalize(angle);
        notifyUpdate();
    }

    @Override
    public void writeSafe(NbtCompound tag) {
        super.writeSafe(tag);
        tag.putFloat("FlexiAngle", angle);
    }

    @Override
    protected void write(NbtCompound tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.putFloat("FlexiAngle", angle);
    }

    @Override
    protected void read(NbtCompound tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        angle = tag.getFloat("FlexiAngle");
    }

    // Create's infinite box makes frustum tests yield NaN (0 * infinity) when looking exactly straight up/down.
    @Override
    public Box getRenderBoundingBox() {
        Box box = new Box(getPos()).expand(1);
        for (BezierConnection bc : getConnections().values())
            box = box.union(bc.getBounds().expand(2));
        return box;
    }

    // Create drops the block entity once the last curve is removed; a flexi track must keep its angle.
    @Override
    public void removeConnection(BlockPos target) {
        BezierConnection removed = getConnections().remove(target);
        notifyUpdate();
        if (removed != null)
            manageFakeTracksAlong(removed, true);
    }
}
