package de.jannik.createrailwaysignal.client;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import com.simibubi.create.content.trains.track.TrackTargetingBehaviour;
import de.jannik.createrailwaysignal.Createrailwaysignal;
import de.jannik.createrailwaysignal.block.PreLightSignalBlockEntity;
import de.jannik.createrailwaysignal.block.TrackLimitBlockEntity;
import de.jannik.createrailwaysignal.config.RailwaySignalConfigs;
import net.createmod.catnip.data.Couple;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.AxisDirection;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SignalDirectionOverlay {
    private static final double RENDER_DISTANCE = 64;
    private static final int CHUNK_RADIUS = 5;
    private static final int REFRESH_INTERVAL = 10;
    private static final double EPSILON = 1.0e-6;
    private static final double HEIGHT_ABOVE_BLOCK = 0.04;
    private static final int UNKNOWN_SECTION_COLOR = 0x808080;

    private static final List<Marker> markers = new ArrayList<>();
    private static final Set<UUID> missingSectionColors = new HashSet<>();
    private static ClientWorld cachedWorld;
    private static int cachedChunkX;
    private static int cachedChunkZ;
    private static int refreshIn;

    private SignalDirectionOverlay() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SignalDirectionOverlay::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(SignalDirectionOverlay::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    private static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        var config = RailwaySignalConfigs.client();
        if (world == null || config == null || !config.showSignalDirectionArrows.get()) {
            clear();
            return;
        }

        Vec3d camera = client.gameRenderer.getCamera().getPos();
        int chunkX = MathHelper.floor(camera.x) >> 4;
        int chunkZ = MathHelper.floor(camera.z) >> 4;
        if (world == cachedWorld && chunkX == cachedChunkX && chunkZ == cachedChunkZ && --refreshIn > 0)
            return;

        if (world != cachedWorld)
            missingSectionColors.clear();
        cachedWorld = world;
        cachedChunkX = chunkX;
        cachedChunkZ = chunkZ;
        refreshIn = REFRESH_INTERVAL;
        refresh(world, chunkX, chunkZ);
    }

    private static void refresh(ClientWorld world, int centerX, int centerZ) {
        markers.clear();
        Set<UUID> missingThisRefresh = new HashSet<>();
        var railways = Create.RAILWAYS.sided(world);
        var graphs = railways.trackNetworks.values();
        for (int x = centerX - CHUNK_RADIUS; x <= centerX + CHUNK_RADIUS; x++) {
            for (int z = centerZ - CHUNK_RADIUS; z <= centerZ + CHUNK_RADIUS; z++) {
                WorldChunk chunk = world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null)
                    continue;

                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity.isRemoved())
                        continue;
                    TrackTargetingBehaviour<?> target = targeting(blockEntity);
                    TrackEdgePoint reference = target == null ? null : target.getEdgePoint();
                    if (reference == null || reference.getType() == null)
                        continue;

                    for (TrackGraph graph : graphs) {
                        TrackEdgePoint point = graph.getPoint(reference.getType(), reference.getId());
                        if (point == null)
                            continue;
                        if (point.edgeLocation == null
                                || !world.getRegistryKey().equals(point.edgeLocation.getFirst().dimension)
                                || !world.getRegistryKey().equals(point.edgeLocation.getSecond().dimension))
                            break;

                        Arrow arrow = resolveArrow(graph, point, target.getTargetDirection(), blockEntity.getPos(),
                                railways.signalEdgeGroups);
                        if (arrow != null) {
                            if (arrow.missingSectionColors() && missingThisRefresh.add(point.getId())
                                    && !missingSectionColors.contains(point.getId()))
                                Createrailwaysignal.LOGGER.debug(
                                        "Track point {} has unsynchronized section colors; displaying gray until available",
                                        point.getId());
                            markers.add(new Marker(blockEntity, arrow));
                        }
                        break;
                    }
                }
            }
        }
        missingSectionColors.clear();
        missingSectionColors.addAll(missingThisRefresh);
    }

    @Nullable
    private static TrackTargetingBehaviour<?> targeting(BlockEntity blockEntity) {
        if (blockEntity instanceof SignalBlockEntity signal)
            return signal.edgePoint;
        if (blockEntity instanceof TrackLimitBlockEntity limit)
            return limit.edgePoint;
        if (blockEntity instanceof PreLightSignalBlockEntity preLight)
            return preLight.edgePoint;
        return null;
    }

    static boolean reverseFor(TrackEdgePoint point, AxisDirection targetDirection) {
        // Create merges opposite-facing signals into one boundary; single-block edge points
        // already store their active travel direction in their own edge location.
        return point instanceof SignalBoundary && targetDirection == AxisDirection.NEGATIVE;
    }

    @Nullable
    static Arrow resolveArrow(TrackGraph graph, TrackEdgePoint point, AxisDirection targetDirection,
                              BlockPos blockPos, Map<UUID, SignalEdgeGroup> signalGroups) {
        Couple<TrackNodeLocation> locations = point.edgeLocation;
        if (locations == null)
            return null;
        boolean reversed = reverseFor(point, targetDirection);
        TrackNode from = graph.locateNode(locations.get(!reversed));
        TrackNode to = graph.locateNode(locations.get(reversed));
        if (from == null || to == null)
            return null;
        TrackEdge edge = graph.getConnectionsFrom(from).get(to);
        if (edge == null || edge.isInterDimensional())
            return null;

        double length = edge.getLength();
        if (!Double.isFinite(length) || length < EPSILON)
            return null;
        double distance = point.getLocationOn(edge);
        if (!Double.isFinite(distance) || distance < -EPSILON || distance > length + EPSILON)
            return null;

        double t = MathHelper.clamp(distance / length, 0, 1);
        double step = Math.min(0.5, 0.25 / length);
        Vec3d behind = edge.getPosition(graph, Math.max(0, t - step));
        Vec3d ahead = edge.getPosition(graph, Math.min(1, t + step));
        Vec3d delta = ahead.subtract(behind);
        Vec3d forward = new Vec3d(delta.x, 0, delta.z).normalize();
        if (forward.lengthSquared() < EPSILON)
            return null;
        Vec3d side = new Vec3d(forward.z, 0, -forward.x);
        int backColor;
        int frontColor;
        boolean missingColors = false;
        if (point instanceof SignalBoundary signal) {
            SignalEdgeGroup backGroup = groupFor(signal, from, signalGroups);
            SignalEdgeGroup frontGroup = groupFor(signal, to, signalGroups);
            missingColors = backGroup == null || frontGroup == null;
            backColor = backGroup == null ? UNKNOWN_SECTION_COLOR : backGroup.color.get().getRGB() & 0xFFFFFF;
            frontColor = frontGroup == null ? UNKNOWN_SECTION_COLOR : frontGroup.color.get().getRGB() & 0xFFFFFF;
        } else {
            UUID sectionId = edge.getEdgeData().getGroupAtPosition(graph, distance);
            SignalEdgeGroup sectionGroup = sectionId == null ? null : signalGroups.get(sectionId);
            missingColors = sectionGroup == null;
            backColor = frontColor = sectionGroup == null
                    ? UNKNOWN_SECTION_COLOR
                    : sectionGroup.color.get().getRGB() & 0xFFFFFF;
        }
        return new Arrow(Vec3d.ofCenter(blockPos).add(0, 0.5 + HEIGHT_ABOVE_BLOCK, 0), forward, side,
                backColor, frontColor, missingColors);
    }

    @Nullable
    private static SignalEdgeGroup groupFor(SignalBoundary signal, TrackNode node,
                                            Map<UUID, SignalEdgeGroup> signalGroups) {
        UUID groupId = signal.getGroup(node);
        return groupId == null ? null : signalGroups.get(groupId);
    }

    private static void render(WorldRenderContext context) {
        var config = RailwaySignalConfigs.client();
        if (config == null || !config.showSignalDirectionArrows.get() || context.world() != cachedWorld
                || markers.isEmpty() || context.consumers() == null || context.matrixStack() == null)
            return;

        Vec3d camera = context.camera().getPos();
        VertexConsumer vertices = context.consumers().getBuffer(RenderLayer.getDebugQuads());
        MatrixStack.Entry matrix = context.matrixStack().peek();
        for (Marker marker : markers) {
            if (marker.blockEntity().isRemoved()
                    || marker.arrow().position().squaredDistanceTo(camera) > RENDER_DISTANCE * RENDER_DISTANCE)
                continue;
            drawArrow(marker.arrow(), camera, matrix, vertices);
        }
    }

    static void drawArrow(Arrow arrow, Vec3d camera, MatrixStack.Entry matrix, VertexConsumer vertices) {
        Vec3d center = arrow.position().subtract(camera);
        Vec3d back = center.subtract(arrow.forward().multiply(0.3));
        Vec3d shoulder = center.add(arrow.forward().multiply(0.05));
        Vec3d tip = center.add(arrow.forward().multiply(0.3));
        Vec3d shaftWidth = arrow.side().multiply(0.035);
        Vec3d headWidth = arrow.side().multiply(0.13);

        vertex(vertices, matrix, back.subtract(shaftWidth), arrow.backColor());
        vertex(vertices, matrix, back.add(shaftWidth), arrow.backColor());
        vertex(vertices, matrix, center.add(shaftWidth), arrow.backColor());
        vertex(vertices, matrix, center.subtract(shaftWidth), arrow.backColor());
        vertex(vertices, matrix, center.subtract(shaftWidth), arrow.frontColor());
        vertex(vertices, matrix, center.add(shaftWidth), arrow.frontColor());
        vertex(vertices, matrix, shoulder.add(shaftWidth), arrow.frontColor());
        vertex(vertices, matrix, shoulder.subtract(shaftWidth), arrow.frontColor());
        vertex(vertices, matrix, shoulder.subtract(headWidth), arrow.frontColor());
        vertex(vertices, matrix, shoulder.add(headWidth), arrow.frontColor());
        vertex(vertices, matrix, tip, arrow.frontColor());
        vertex(vertices, matrix, tip, arrow.frontColor());
    }

    private static void vertex(VertexConsumer vertices, MatrixStack.Entry matrix, Vec3d position, int color) {
        vertices.vertex(matrix.getPositionMatrix(), (float) position.x, (float) position.y, (float) position.z)
                .color((color >> 16) & 255, (color >> 8) & 255, color & 255, 255).next();
    }

    private static void clear() {
        markers.clear();
        missingSectionColors.clear();
        cachedWorld = null;
        refreshIn = 0;
    }

    record Arrow(Vec3d position, Vec3d forward, Vec3d side, int backColor, int frontColor,
                 boolean missingSectionColors) {
    }

    private record Marker(BlockEntity blockEntity, Arrow arrow) {
    }
}
