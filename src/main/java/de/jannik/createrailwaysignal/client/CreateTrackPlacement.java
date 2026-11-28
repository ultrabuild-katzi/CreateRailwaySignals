package de.jannik.createrailwaysignal.client;

import com.simibubi.create.content.trains.track.TrackPlacement;

public final class CreateTrackPlacement {
    private static TrackPlacement.PlacementInfo lastPlacement;

    private CreateTrackPlacement() {
    }

    public static TrackPlacement.PlacementInfo getLastPlacement() {
        return lastPlacement;
    }

    public static void setLastPlacement(TrackPlacement.PlacementInfo placement) {
        lastPlacement = placement;
    }
}
