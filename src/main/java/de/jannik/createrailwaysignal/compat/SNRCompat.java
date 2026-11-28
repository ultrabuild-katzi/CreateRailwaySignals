package de.jannik.createrailwaysignal.compat;

import com.railwayteam.railways.registry.CRCreativeModeTabs;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackMaterial;
import de.jannik.createrailwaysignal.Createrailwaysignal;
import de.jannik.createrailwaysignal.flexi.FlexiTrackContent;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Comparator;

public final class SNRCompat {

    public static final String MOD_ID = "railways";

    private SNRCompat() {
    }

    // Called after Steam 'n' Rails has registered its blocks, regardless of Fabric entrypoint order.
    public static void registerTracks() {
        var materials = Registries.BLOCK.stream()
                .filter(block -> block instanceof TrackBlock)
                .map(block -> ((TrackBlock) block).getMaterial())
                .filter(material -> material.isFromMod(MOD_ID))
                .distinct()
                .sorted(Comparator.comparing(material -> material.id.toString()))
                .toList();
        for (TrackMaterial material : materials) {
            Identifier original = Registries.ITEM.getId(material.getBlock().asItem());
            Identifier id = new Identifier(Createrailwaysignal.MOD_ID,
                    "snr_flexi_" + original.getPath().replaceFirst("^track_", ""));
            var item = FlexiTrackContent.registerVariant(id, material);
            ItemGroupEvents.modifyEntriesEvent(CRCreativeModeTabs.getTracksTabKey())
                    .register(entries -> {
                        var originalItem = material.getBlock().asItem();
                        if (entries.getDisplayStacks().stream().anyMatch(stack -> stack.isOf(originalItem)))
                            entries.addAfter(originalItem, item);
                    });
        }
        Createrailwaysignal.LOGGER.info("SNRCompat: registered {} Flexi Track variants", materials.size());
    }

    public static double curveRadiusScale(TrackMaterial material) {
        Identifier type = material.trackType.id;
        if (!type.getNamespace().equals(MOD_ID))
            return 1;
        return switch (type.getPath()) {
            case "wide_gauge" -> 2;
            case "narrow_gauge", "universal" -> 0.5;
            default -> 1;
        };
    }
}
