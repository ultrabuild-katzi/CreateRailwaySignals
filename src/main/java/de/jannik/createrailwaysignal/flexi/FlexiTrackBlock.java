package de.jannik.createrailwaysignal.flexi;

import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.graph.TrackNodeLocation.DiscoveredLocation;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackPropagator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A track block whose single axis can point in any horizontal direction. All connections are
 * Bezier curves that start at the block centre, so graph nodes always sit on Create's half-block grid.
 */
public class FlexiTrackBlock extends TrackBlock {

    private static final VoxelShape OUTLINE = Block.createCuboidShape(0, 0, 0, 16, 3, 16);
    private BlockEntityType<FlexiTrackBlockEntity> blockEntityType;

    public FlexiTrackBlock(Settings settings) {
        this(settings, TrackMaterial.ANDESITE);
    }

    public FlexiTrackBlock(Settings settings, TrackMaterial material) {
        super(settings, material);
        setDefaultState(getDefaultState().with(HAS_BE, true));
    }

    public void setBlockEntityType(BlockEntityType<FlexiTrackBlockEntity> type) {
        blockEntityType = type;
    }

    public static float getAngle(BlockView world, BlockPos pos) {
        return world != null && world.getBlockEntity(pos) instanceof FlexiTrackBlockEntity be ? be.getAngle() : 0;
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return withWater(getDefaultState().with(HAS_BE, true), ctx);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (!world.isClient && placer instanceof PlayerEntity player
                && world.getBlockEntity(pos) instanceof FlexiTrackBlockEntity be)
            be.setAngle(FlexiAngles.placementAngle(player));
    }

    @Override
    public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (hasConnections(world, pos))
            TrackPropagator.onRailAdded(world, pos, state);
    }

    public static boolean hasConnections(BlockView world, BlockPos pos) {
        return world.getBlockEntity(pos) instanceof TrackBlockEntity be && !be.getConnections().isEmpty();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType.instantiate(pos, state);
    }

    @Override
    public BlockEntityType<? extends TrackBlockEntity> getBlockEntityType() {
        return blockEntityType;
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public Vec3d getUpNormal(BlockView world, BlockPos pos, BlockState state) {
        return new Vec3d(0, 1, 0);
    }

    @Override
    public List<Vec3d> getTrackAxes(BlockView world, BlockPos pos, BlockState state) {
        return List.of(FlexiAngles.axis(getAngle(world, pos)));
    }

    @Override
    public Vec3d getCurveStart(BlockView world, BlockPos pos, BlockState state, Vec3d axis) {
        return Vec3d.ofBottomCenter(pos);
    }

    @Override
    public int getYOffsetAt(BlockView world, BlockPos pos, BlockState state, Vec3d end) {
        return 0;
    }

    @Override
    public Collection<DiscoveredLocation> getConnected(BlockView worldIn, BlockPos pos, BlockState state,
                                                       boolean linear, TrackNodeLocation connectedTo) {
        // Flexi tracks have no straight segment, so curve ends are returned even for linear queries;
        // TrackPropagator seeds its start-node search with linear=true and would otherwise find nothing.
        List<DiscoveredLocation> list = new ArrayList<>();
        BlockView world = connectedTo != null && worldIn instanceof ServerWorld serverWorld
                ? serverWorld.getServer().getWorld(connectedTo.dimension) : worldIn;
        if (world == null || !(world.getBlockEntity(pos) instanceof TrackBlockEntity trackBE))
            return list;

        trackBE.getConnections().forEach((connectedPos, bc) -> ITrackBlock.addToListIfConnected(connectedTo, list,
                (d, first) -> d == 1 ? Vec3d.of(bc.bePositions.get(first)) : bc.starts.get(first),
                bc.normals::get,
                first -> world instanceof World level ? level.getRegistryKey() : World.OVERWORLD,
                bc::yOffsetAt, null, bc,
                (first, v) -> ITrackBlock.getMaterialSimple(world, v, bc.getMaterial())));
        return list;
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return OUTLINE;
    }

    @Override
    public VoxelShape getRaycastShape(BlockState state, BlockView world, BlockPos pos) {
        return OUTLINE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return material.getBlock().getCollisionShape(material.getBlock().getDefaultState(), world, pos, context);
    }

    @Override
    public BlockState getBogeyAnchor(BlockView world, BlockPos pos, BlockState state) {
        return material.getBlock().getBogeyAnchor(world, pos, state);
    }
}
