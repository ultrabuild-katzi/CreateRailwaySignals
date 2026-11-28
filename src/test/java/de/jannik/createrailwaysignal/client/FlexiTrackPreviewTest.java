package de.jannik.createrailwaysignal.client;

import de.jannik.createrailwaysignal.flexi.FlexiAngles;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

public final class FlexiTrackPreviewTest {
    public static void main(String[] args) {
        RecordingConsumer target = new RecordingConsumer();
        VertexConsumer ghost = new FlexiTrackPlacementPreview.AlphaVertexConsumer(target, 0.5f);
        ghost.vertex(1, 2, 3).color(10, 20, 30, 200).texture(0.25f, 0.75f)
                .overlay(1, 2).light(3, 4).normal(0, 1, 0).next();
        if (target.alpha != 100 || target.red != 10 || target.green != 20 || target.blue != 30 || !target.ended)
            throw new AssertionError("Ghost vertex color or alpha was not forwarded");
        target.ended = false;
        ghost.vertex(1, 2, 3, 1, 0.5f, 0, 0.8f, 0.25f, 0.75f, 0, 0, 0, 1, 0);
        if (target.alpha != 102 || target.red != 255 || target.green != 127 || target.blue != 0 || !target.ended)
            throw new AssertionError("Bulk model vertex did not preserve translucent color");
        ghost.fixedColor(40, 50, 60, 255);
        if (target.alpha != 127 || target.red != 40 || target.green != 50 || target.blue != 60)
            throw new AssertionError("Ghost fixed color was not made translucent");

        UUID player = UUID.randomUUID();
        FlexiAngles.setLocked(player, -45f);
        if (FlexiAngles.getLocked(player) != 315f)
            throw new AssertionError("Locked preview angle was not normalized");
        Vec3d axis = FlexiAngles.axis(FlexiAngles.getLocked(player));
        if (Math.abs(axis.x + Math.sqrt(0.5)) > 1e-6 || Math.abs(axis.z - Math.sqrt(0.5)) > 1e-6)
            throw new AssertionError("Preview angle axis is incorrect");
        FlexiAngles.setLocked(player, null);
        if (FlexiAngles.getLocked(player) != null)
            throw new AssertionError("Locked preview angle was not cleared");
        System.out.println("Flexi Track preview alpha and angle regression checks passed");
    }

    private static final class RecordingConsumer implements VertexConsumer {
        int red;
        int green;
        int blue;
        int alpha;
        boolean ended;

        @Override public VertexConsumer vertex(double x, double y, double z) { return this; }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.alpha = alpha;
            return this;
        }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void next() { ended = true; }
        @Override public void fixedColor(int red, int green, int blue, int alpha) { color(red, green, blue, alpha); }
        @Override public void unfixColor() { }
    }
}
