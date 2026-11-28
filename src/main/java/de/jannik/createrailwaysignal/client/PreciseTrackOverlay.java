package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.content.trains.track.ITrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockItem;
import com.simibubi.create.content.trains.track.TrackBlockOutline;
import com.simibubi.create.content.trains.track.TrackPlacement;
import de.jannik.createrailwaysignal.config.RailwaySignalConfigs;
import de.jannik.createrailwaysignal.mixin.PlacementInfoAccessor;
import de.jannik.createrailwaysignal.util.TrackCantMath;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class PreciseTrackOverlay {

    private PreciseTrackOverlay() {
    }

    public static void render(DrawContext context, float tickDelta) {
        var config = RailwaySignalConfigs.client();
        if (config == null || !config.showPreciseTrackOverlay.get())
            return;

        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        if (player == null || client.options.hudHidden || client.interactionManager == null
                || client.interactionManager.getCurrentGameMode() == GameMode.SPECTATOR)
            return;

        if (!(player.getMainHandStack().getItem() instanceof TrackBlockItem)
                && !(player.getOffHandStack().getItem() instanceof TrackBlockItem))
            return;

        List<String> lines = placementLines(CreateTrackPlacement.getLastPlacement());
        if (lines.isEmpty())
            lines = hoveredCurveLines();
        if (lines.isEmpty())
            lines = hoveredTrackLines(client, player);
        if (lines.isEmpty())
            return;

        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        int y = height - 62 - lines.size() * 9;
        for (String line : lines) {
            int x = (width - client.textRenderer.getWidth(line)) / 2;
            context.drawTextWithShadow(client.textRenderer, line, x, y, 0xFFFFFF);
            y += 9;
        }
    }

    private static List<String> placementLines(TrackPlacement.PlacementInfo placement) {
        if (!(placement instanceof PlacementInfoAccessor info))
            return List.of();

        BezierConnection curve = info.createRailwaySignal$getCurve();
        if (curve != null)
            return curveLines(curve, "Track Placement", null);

        Vec3d from = info.createRailwaySignal$getEnd1();
        Vec3d to = info.createRailwaySignal$getEnd2();
        Vec3d axis = info.createRailwaySignal$getAxis1();
        if (from == null || to == null || axis == null)
            return List.of();

        Vec3d delta = to.subtract(from);
        return List.of(String.format(Locale.ROOT,
                "Track Placement | Axis: %s | Δ=[%s, %s, %s] | L=%s | Grad=%s",
                heading(axis), number(delta.x), number(delta.y), number(delta.z),
                number(from.distanceTo(to)), gradient(delta)));
    }

    private static List<String> hoveredCurveLines() {
        TrackBlockOutline.BezierPointSelection selection = TrackBlockOutline.result;
        if (selection == null)
            return List.of();
        BezierConnection curve = selection.blockEntity().getConnections().get(selection.loc().curveTarget());
        if (curve == null)
            return List.of();
        return curveLines(curve, "Hovered Curve", selection);
    }

    private static List<String> curveLines(BezierConnection curve, String title,
                                           TrackBlockOutline.BezierPointSelection selection) {
        Vec3d from = curve.starts.getFirst();
        Vec3d to = curve.starts.getSecond();
        Vec3d delta = to.subtract(from);
        double radius = selection == null
                ? TrackCantMath.estimateRadiusMeters(curve)
                : sampledRadius(curve, curve.getSegmentT(selection.loc().segment()));
        String firstAxis = heading(curve.axes.getFirst());
        String secondAxis = heading(curve.axes.getSecond());
        String radiusText = Double.isFinite(radius) ? Integer.toString((int) Math.round(radius)) : "∞";

        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT,
                "%s | Axis: %s -> %s | Δ=[%s, %s, %s] | L=%s | R=%s | Grad=%s",
                title, firstAxis, secondAxis, number(delta.x), number(delta.y), number(delta.z),
                number(curve.getLength()), radiusText, gradient(delta)));
        if (selection != null) {
            lines.add(String.format(Locale.ROOT,
                    "At curve point | Pos: [%s, %s, %s] | Axis: %s | R=%s",
                    number(selection.vec().x), number(selection.vec().y),
                    number(selection.vec().z), heading(selection.direction()),
                    radiusText(sampledRadius(curve, curve.getSegmentT(selection.loc().segment())))));
        }
        return lines;
    }

    private static List<String> hoveredTrackLines(MinecraftClient client, PlayerEntity player) {
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || client.world == null)
            return List.of();

        Hand hand = Hand.MAIN_HAND;
        ItemStack stack = player.getMainHandStack();
        if (!(stack.getItem() instanceof TrackBlockItem)) {
            hand = Hand.OFF_HAND;
            stack = player.getOffHandStack();
        }
        if (!(stack.getItem() instanceof TrackBlockItem trackItem))
            return List.of();

        BlockPos pos = hit.getBlockPos();
        World world = client.world;
        var state = world.getBlockState(pos);
        boolean preview = false;
        ItemPlacementContext placementContext = new ItemPlacementContext(player, hand, stack, hit);
        if (!(state.getBlock() instanceof ITrackBlock) && !state.canReplace(placementContext)) {
            pos = pos.offset(hit.getSide());
            state = trackItem.getPlacementState(placementContext);
            if (state == null)
                return List.of();
            preview = true;
        }
        if (!(state.getBlock() instanceof ITrackBlock track))
            return List.of();

        Vec3d axis = track.getNearestTrackAxis(world, pos, state, player.getRotationVec(1.0F)).getFirst();
        Vec3d normal = track.getUpNormal(world, pos, state);
        return List.of(String.format(Locale.ROOT,
                "%s | Pos: [%d, %d, %d] | Axis: %s | Grad=%s | Tilt=%s",
                preview ? "Track Preview" : "Track Block",
                pos.getX(), pos.getY(), pos.getZ(), heading(axis), gradient(axis),
                number(Math.toDegrees(Math.atan2(Math.hypot(normal.x, normal.z), normal.y))) + "°"));
    }

    private static double sampledRadius(BezierConnection curve, double t) {
        double span = 1.0 / Math.max(16, curve.getSegmentCount());
        double t0 = Math.max(0, t - span);
        double t1 = t;
        double t2 = Math.min(1, t + span);
        if (t0 == t1 || t1 == t2)
            return TrackCantMath.estimateRadiusMeters(curve);

        Vec3d a = curve.getPosition(t0);
        Vec3d b = curve.getPosition(t1);
        Vec3d c = curve.getPosition(t2);
        double ab = a.distanceTo(b);
        double bc = b.distanceTo(c);
        double ca = c.distanceTo(a);
        double area = b.subtract(a).crossProduct(c.subtract(a)).length() / 2;
        if (area < 1.0e-8)
            return Double.POSITIVE_INFINITY;
        return ab * bc * ca / (4 * area);
    }

    private static String heading(Vec3d direction) {
        double degrees = Math.toDegrees(Math.atan2(direction.x, direction.z));
        return number((degrees + 360) % 360) + "°";
    }

    private static String gradient(Vec3d delta) {
        double horizontal = Math.hypot(delta.x, delta.z);
        if (horizontal < 1.0e-8)
            return "—";
        return number(delta.y * 1000 / horizontal) + "‰";
    }

    private static String number(double value) {
        if (!Double.isFinite(value))
            return "∞";
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String radiusText(double radius) {
        return Double.isFinite(radius) ? Integer.toString((int) Math.round(radius)) : "∞";
    }
}
