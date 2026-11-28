package de.jannik.createrailwaysignal.flexi;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Angle convention matches the precise track overlay: 0° = +Z (south), 90° = +X (east).
 */
public final class FlexiAngles {

    private static final Map<UUID, Float> LOCKED = new ConcurrentHashMap<>();

    private FlexiAngles() {
    }

    public static Float getLocked(UUID player) {
        return LOCKED.get(player);
    }

    public static void setLocked(UUID player, Float angle) {
        if (angle == null || !Float.isFinite(angle))
            LOCKED.remove(player);
        else
            LOCKED.put(player, normalize(angle));
    }

    public static float lookAngle(PlayerEntity player) {
        return normalize(Math.round(-player.getYaw()));
    }

    public static float placementAngle(PlayerEntity player) {
        Float locked = getLocked(player.getUuid());
        return locked != null ? locked : lookAngle(player);
    }

    public static float normalize(float degrees) {
        float result = degrees % 360f;
        if (result < 0)
            result += 360f;
        return result;
    }

    public static Vec3d axis(float degrees) {
        double radians = Math.toRadians(degrees);
        return new Vec3d(Math.sin(radians), 0, Math.cos(radians));
    }
}
