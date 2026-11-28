package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.signal.EdgeGroupColor;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.content.trains.signal.SignalEdgeGroup;
import com.simibubi.create.content.trains.signal.TrackEdgePoint;
import com.simibubi.create.content.trains.track.BezierConnection;
import de.jannik.createrailwaysignal.config.CRailwaySignalClientConfig;
import de.jannik.createrailwaysignal.graph.PreLightSignalBoundary;
import de.jannik.createrailwaysignal.graph.SpeedSignalBoundary;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.AxisDirection;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SignalDirectionOverlayTest {
    private static final Vec3d UP = new Vec3d(0, 1, 0);
    private static final RegistryKey<World> DIMENSION = RegistryKey.of(
            new Identifier("minecraft", "dimension"), new Identifier("minecraft", "overworld"));

    public static void main(String[] args) {
        checkConfig();
        checkSignalDirections();
        checkDirectionalModSignals();
        checkColors();
        checkCurve();
        checkSlopeAndInvalidEdges();
        checkBanking();
        System.out.println("Signal direction overlay regression checks passed");
    }

    private static void checkConfig() {
        var configured = new ForgeConfigSpec.Builder().configure(builder -> {
            CRailwaySignalClientConfig config = new CRailwaySignalClientConfig();
            config.registerAll(builder);
            return config;
        });
        ForgeConfigSpec.ValueSpec setting = configured.getRight().getRaw(
                List.of("trackOverlay", "showSignalDirectionArrows"));
        if (setting == null || !Boolean.FALSE.equals(setting.getDefault()))
            throw new AssertionError("Signal direction option must be a client track overlay and default to off");
    }

    private static void checkSignalDirections() {
        Fixture fixture = straight(new Vec3d(0, 0, 0), new Vec3d(8, 0, 0), UP);
        SignalBoundary signal = new SignalBoundary();
        signal.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 3);
        BlockPos positiveBlock = new BlockPos(-7, 5, 11);
        BlockPos negativeBlock = new BlockPos(25, 3, -9);
        BlockPos secondPositiveBlock = new BlockPos(0, -4, 20);
        signal.blockEntities.getFirst().put(positiveBlock, false);

        var positive = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, positiveBlock);
        assertOnTopOfBlock(positive, positiveBlock);
        assertClose(new Vec3d(1, 0, 0), positive.forward(), "Positive signal direction is reversed");
        if (!signal.canNavigateVia(fixture.second()) || signal.canNavigateVia(fixture.first()))
            throw new AssertionError("Positive arrow does not agree with Create navigation");

        signal.blockEntities.getFirst().clear();
        signal.blockEntities.getSecond().put(negativeBlock, false);
        var negative = requireArrow(fixture.graph(), signal, AxisDirection.NEGATIVE, negativeBlock);
        assertOnTopOfBlock(negative, negativeBlock);
        assertClose(positive.forward().multiply(-1), negative.forward(), "Negative signal direction is reversed");
        if (!signal.canNavigateVia(fixture.first()) || signal.canNavigateVia(fixture.second()))
            throw new AssertionError("Negative arrow does not agree with Create navigation");

        signal.blockEntities.getFirst().put(positiveBlock, false);
        signal.blockEntities.getFirst().put(secondPositiveBlock, false);
        if (!signal.canNavigateVia(fixture.first()) || !signal.canNavigateVia(fixture.second()))
            throw new AssertionError("A dual signal should allow both displayed directions");
        var secondPositive = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, secondPositiveBlock);
        assertOnTopOfBlock(secondPositive, secondPositiveBlock);
        assertClose(positive.forward(), secondPositive.forward(), "Signals on the same side changed direction");
        if (positive.position().equals(secondPositive.position()))
            throw new AssertionError("Signals sharing a graph point must have separate block-top arrows");

        RecordingConsumer forwardVertices = draw(positive);
        RecordingConsumer reverseVertices = draw(negative);
        if (forwardVertices.positions.size() != 12 || reverseVertices.positions.size() != 12)
            throw new AssertionError("Each arrow must contain two shaft halves and an arrowhead");
        if (forwardVertices.opaqueVertices != 12 || reverseVertices.opaqueVertices != 12)
            throw new AssertionError("Arrow vertices must be visible and opaque");
        Vec3d head = forwardVertices.positions.get(10);
        Vec3d shoulder = forwardVertices.positions.get(8).add(forwardVertices.positions.get(9)).multiply(0.5);
        if (head.subtract(shoulder).dotProduct(positive.forward()) <= 0)
            throw new AssertionError("Arrowhead does not point in the affected travel direction");
        Vec3d forwardShaft = forwardVertices.positions.get(0).add(forwardVertices.positions.get(1)).multiply(0.5);
        assertClose(positive.position().subtract(positive.forward().multiply(0.3)), forwardShaft,
                "Arrow is not centered on the block");

        Vec3d camera = new Vec3d(2, 5, -4);
        RecordingConsumer relativeVertices = new RecordingConsumer();
        SignalDirectionOverlay.drawArrow(positive, camera, new MatrixStack().peek(), relativeVertices);
        for (int i = 0; i < forwardVertices.positions.size(); i++)
            assertClose(forwardVertices.positions.get(i).subtract(camera), relativeVertices.positions.get(i),
                    "Arrow vertex is not camera-relative");
    }

    private static void checkDirectionalModSignals() {
        Fixture fixture = straight(new Vec3d(0, 0, 0), new Vec3d(8, 0, 0), UP);
        SpeedSignalBoundary speed = new SpeedSignalBoundary();
        speed.setLocation(Couple.create(fixture.second().getLocation(), fixture.first().getLocation()), 2);
        BlockPos speedBlock = new BlockPos(2, 1, 9);
        var speedArrow = requireArrow(fixture.graph(), speed, AxisDirection.NEGATIVE, speedBlock);
        assertOnTopOfBlock(speedArrow, speedBlock);
        assertClose(new Vec3d(-1, 0, 0), speedArrow.forward(), "Speed signal arrow ignores its directed edge");
        if (speed.isPrimary(fixture.second()))
            throw new AssertionError("Speed arrow disagrees with the train's directional speed check");

        PreLightSignalBoundary preLight = new PreLightSignalBoundary();
        preLight.setLocation(Couple.create(fixture.second().getLocation(), fixture.first().getLocation()), 2);
        BlockPos preLightBlock = new BlockPos(6, 2, -8);
        var previewArrow = requireArrow(fixture.graph(), preLight, AxisDirection.POSITIVE, preLightBlock);
        assertOnTopOfBlock(previewArrow, preLightBlock);
        assertClose(speedArrow.forward(), previewArrow.forward(), "Pre-light arrow ignores its directed edge");
        if (preLight.isPrimary(fixture.second()))
            throw new AssertionError("Pre-light arrow disagrees with its train lookahead");
    }

    private static void checkColors() {
        Fixture fixture = straight(Vec3d.ZERO, new Vec3d(8, 0, 0), UP);
        fixture.graph().color = new Color(0xFF123456);
        BlockPos block = new BlockPos(4, 3, 5);
        UUID sectionId = UUID.randomUUID();
        SignalEdgeGroup section = new SignalEdgeGroup(sectionId);
        section.color = EdgeGroupColor.GREEN;
        Map<UUID, SignalEdgeGroup> groups = new HashMap<>();
        groups.put(sectionId, section);
        fixture.graph().getConnectionsFrom(fixture.first()).get(fixture.second())
                .getEdgeData().setSingleSignalGroup(null, sectionId);
        SpeedSignalBoundary speed = new SpeedSignalBoundary();
        speed.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 3);
        var speedArrow = requireArrow(fixture.graph(), speed, AxisDirection.POSITIVE, block, groups);
        assertColors(speedArrow, 0x51C054, 0x51C054, false);
        assertVertexColors(draw(speedArrow), 0x51C054, 0x51C054);

        PreLightSignalBoundary preLight = new PreLightSignalBoundary();
        preLight.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 3);
        assertColors(requireArrow(fixture.graph(), preLight, AxisDirection.NEGATIVE, block, groups),
                0x51C054, 0x51C054, false);
        section.color = EdgeGroupColor.BLUE;
        assertColors(requireArrow(fixture.graph(), speed, AxisDirection.POSITIVE, block, groups),
                0x5391E1, 0x5391E1, false);
        fixture.graph().color = new Color(0xFFAA5500);
        assertColors(requireArrow(fixture.graph(), speed, AxisDirection.POSITIVE, block, groups),
                0x5391E1, 0x5391E1, false);

        SignalBoundary signal = new SignalBoundary();
        signal.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 3);
        UUID behindId = UUID.randomUUID();
        UUID aheadId = UUID.randomUUID();
        SignalEdgeGroup behind = new SignalEdgeGroup(behindId);
        behind.color = EdgeGroupColor.BLUE;
        SignalEdgeGroup ahead = new SignalEdgeGroup(aheadId);
        ahead.color = EdgeGroupColor.ORANGE;
        groups.put(behindId, behind);
        groups.put(aheadId, ahead);
        signal.groups.set(signal.isPrimary(fixture.first()), behindId);
        signal.groups.set(signal.isPrimary(fixture.second()), aheadId);

        var positive = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups);
        var negative = requireArrow(fixture.graph(), signal, AxisDirection.NEGATIVE, block, groups);
        assertColors(positive, 0x5391E1, 0xE36E36, false);
        assertColors(negative, 0xE36E36, 0x5391E1, false);
        RecordingConsumer vertices = draw(positive);
        assertVertexColors(vertices, 0x5391E1, 0xE36E36);
        assertVertexColors(draw(negative), 0xE36E36, 0x5391E1);
        assertClose(positive.position(), vertices.positions.get(2).add(vertices.positions.get(3)).multiply(0.5),
                "Arrow colors must meet at its midpoint");
        assertClose(vertices.positions.get(2), vertices.positions.get(5), "Color split has a gap");
        assertClose(vertices.positions.get(3), vertices.positions.get(4), "Color split has a gap");

        ahead.color = EdgeGroupColor.GREEN;
        assertColors(requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups),
                0x5391E1, 0x51C054, false);
        signal.groups.set(signal.isPrimary(fixture.second()), behindId);
        var sameSection = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups);
        assertColors(sameSection, 0x5391E1, 0x5391E1, false);
        assertVertexColors(draw(sameSection), 0x5391E1, 0x5391E1);

        signal.groups.set(signal.isPrimary(fixture.second()), aheadId);
        groups.remove(behindId);
        var waiting = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups);
        assertColors(waiting, 0x808080, 0x51C054, true);
        assertVertexColors(draw(waiting), 0x808080, 0x51C054);
        groups.put(behindId, behind);
        assertColors(requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups),
                0x5391E1, 0x51C054, false);
        signal.groups.set(signal.isPrimary(fixture.first()), null);
        assertColors(requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, groups),
                0x808080, 0x51C054, true);
    }

    private static void checkCurve() {
        Vec3d start = new Vec3d(0, 0, 0);
        Vec3d end = new Vec3d(8, 0, 8);
        BezierConnection curve = new BezierConnection(
                Couple.create(BlockPos.ORIGIN, new BlockPos(8, 0, 8)), Couple.create(start, end),
                Couple.create(new Vec3d(1, 0, 0), new Vec3d(0, 0, -1)), Couple.create(UP, UP),
                true, false, null);
        Fixture fixture = graph(start, end, UP, curve);
        SignalBoundary signal = new SignalBoundary();
        signal.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()),
                curve.getLength() * 0.25);

        BlockPos forwardBlock = new BlockPos(15, 2, -3);
        BlockPos reverseBlock = new BlockPos(-4, 3, 15);
        var forward = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, forwardBlock);
        var reverse = requireArrow(fixture.graph(), signal, AxisDirection.NEGATIVE, reverseBlock);
        assertOnTopOfBlock(forward, forwardBlock);
        assertOnTopOfBlock(reverse, reverseBlock);
        if (forward.forward().dotProduct(reverse.forward()) > -0.999)
            throw new AssertionError("Curve directions are not opposite");
        Vec3d expectedTangent = curve.getPosition(0.26).subtract(curve.getPosition(0.24)).normalize();
        if (forward.forward().dotProduct(expectedTangent) < 0.999)
            throw new AssertionError("Curve arrow does not follow the track tangent");
    }

    private static void checkSlopeAndInvalidEdges() {
        Vec3d slopeNormal = new Vec3d(-1, 2, 0).normalize();
        Fixture fixture = straight(new Vec3d(0, 0, 0), new Vec3d(8, 4, 0), slopeNormal);
        SpeedSignalBoundary signal = new SpeedSignalBoundary();
        signal.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 2);
        BlockPos block = new BlockPos(4, 10, 5);
        var arrow = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block);
        assertClose(new Vec3d(1, 0, 0), arrow.forward(), "Slope direction must be projected onto the block top");
        assertOnTopOfBlock(arrow, block);

        signal.position = 100;
        if (SignalDirectionOverlay.resolveArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, Map.of()) != null)
            throw new AssertionError("Invalid graph positions must not produce an arrow");
        signal.setLocation(Couple.create(fixture.first().getLocation(),
                new TrackNodeLocation(100, 0, 0).in(DIMENSION)), 2);
        if (SignalDirectionOverlay.resolveArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block, Map.of()) != null)
            throw new AssertionError("Missing graph nodes must not produce an arrow");

        Fixture vertical = straight(Vec3d.ZERO, new Vec3d(0, 4, 0), UP);
        signal.setLocation(Couple.create(vertical.first().getLocation(), vertical.second().getLocation()), 2);
        if (SignalDirectionOverlay.resolveArrow(vertical.graph(), signal, AxisDirection.POSITIVE, block, Map.of()) != null)
            throw new AssertionError("A vertical edge has no horizontal block-top direction");
    }

    private static void checkBanking() {
        Vec3d bankedNormal = new Vec3d(0, Math.sqrt(3) / 2, 0.5);
        Fixture fixture = straight(new Vec3d(0, 0, 0), new Vec3d(8, 0, 0), bankedNormal);
        Fixture invertedFixture = straight(new Vec3d(0, 0, 0), new Vec3d(8, 0, 0),
                new Vec3d(0, Math.sqrt(3) / 2, -0.5));
        SpeedSignalBoundary signal = new SpeedSignalBoundary();
        signal.setLocation(Couple.create(fixture.first().getLocation(), fixture.second().getLocation()), 4);
        BlockPos block = new BlockPos(3, 4, 5);
        var normal = requireArrow(fixture.graph(), signal, AxisDirection.POSITIVE, block);
        var inverted = requireArrow(invertedFixture.graph(), signal, AxisDirection.POSITIVE, block);
        assertOnTopOfBlock(normal, block);
        assertOnTopOfBlock(inverted, block);
        assertClose(normal.position(), inverted.position(), "Banking moved the block-top arrow");
        assertClose(normal.forward(), inverted.forward(), "Banking changed the signal direction");
        assertClose(normal.side(), inverted.side(), "Banking tilted the block-top arrow");
    }

    private static Fixture straight(Vec3d start, Vec3d end, Vec3d normal) {
        return graph(start, end, normal, null);
    }

    private static Fixture graph(Vec3d start, Vec3d end, Vec3d normal, BezierConnection curve) {
        TrackGraph graph = new TrackGraph();
        TrackNode first = new TrackNode(new TrackNodeLocation(start).in(DIMENSION), 1, normal);
        TrackNode second = new TrackNode(new TrackNodeLocation(end).in(DIMENSION), 2, normal);
        graph.addNode(first);
        graph.addNode(second);
        graph.putConnection(first, second, new TrackEdge(first, second, curve, null));
        graph.putConnection(second, first, new TrackEdge(second, first, curve == null ? null : curve.secondary(), null));
        return new Fixture(graph, first, second);
    }

    private static SignalDirectionOverlay.Arrow requireArrow(TrackGraph graph, TrackEdgePoint point,
                                                               AxisDirection direction, BlockPos block) {
        return requireArrow(graph, point, direction, block, Map.of());
    }

    private static SignalDirectionOverlay.Arrow requireArrow(TrackGraph graph, TrackEdgePoint point,
                                                               AxisDirection direction, BlockPos block,
                                                               Map<UUID, SignalEdgeGroup> groups) {
        var arrow = SignalDirectionOverlay.resolveArrow(graph, point, direction, block, groups);
        if (arrow == null)
            throw new AssertionError("Expected a graph-bound signal arrow");
        return arrow;
    }

    private static void assertColors(SignalDirectionOverlay.Arrow arrow, int back, int front, boolean missing) {
        if (arrow.backColor() != back || arrow.frontColor() != front || arrow.missingSectionColors() != missing)
            throw new AssertionError("Unexpected arrow section colors: " + arrow);
    }

    private static void assertVertexColors(RecordingConsumer vertices, int back, int front) {
        if (vertices.colors.size() != 12 || vertices.opaqueVertices != 12)
            throw new AssertionError("Arrow colors must contain 12 opaque vertices");
        for (int i = 0; i < vertices.colors.size(); i++) {
            int expected = i < 4 ? back : front;
            if (vertices.colors.get(i) != expected)
                throw new AssertionError("Arrow has an incorrect or blended color at vertex " + i);
        }
    }

    private static void assertOnTopOfBlock(SignalDirectionOverlay.Arrow arrow, BlockPos block) {
        assertClose(new Vec3d(block.getX() + 0.5, block.getY() + 1.04, block.getZ() + 0.5), arrow.position(),
                "Arrow is not centered immediately above its signal block");
        for (Vec3d vertex : draw(arrow).positions) {
            if (Math.abs(vertex.y - arrow.position().y) > 1.0e-5
                    || vertex.x < block.getX() || vertex.x > block.getX() + 1
                    || vertex.z < block.getZ() || vertex.z > block.getZ() + 1)
                throw new AssertionError("Arrow vertex is not flat and within the block top: " + vertex);
        }
    }

    private static RecordingConsumer draw(SignalDirectionOverlay.Arrow arrow) {
        RecordingConsumer consumer = new RecordingConsumer();
        SignalDirectionOverlay.drawArrow(arrow, Vec3d.ZERO, new MatrixStack().peek(), consumer);
        return consumer;
    }

    private static void assertClose(Vec3d expected, Vec3d actual, String message) {
        if (expected.distanceTo(actual) > 1.0e-5)
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
    }

    private record Fixture(TrackGraph graph, TrackNode first, TrackNode second) {
    }

    private static final class RecordingConsumer implements VertexConsumer {
        final List<Vec3d> positions = new ArrayList<>();
        final List<Integer> colors = new ArrayList<>();
        int opaqueVertices;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            positions.add(new Vec3d(x, y, z));
            return this;
        }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) {
            colors.add(red << 16 | green << 8 | blue);
            if (alpha == 255)
                opaqueVertices++;
            return this;
        }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void next() { }
        @Override public void fixedColor(int red, int green, int blue, int alpha) { }
        @Override public void unfixColor() { }
    }
}
