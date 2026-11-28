package de.jannik.createrailwaysignal.flexi;

import com.simibubi.create.content.trains.track.TrackMaterial;
import de.jannik.createrailwaysignal.Createrailwaysignal;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class FlexiTrackContent {

    public static final Identifier ID = new Identifier(Createrailwaysignal.MOD_ID, "flexi_track");
    public static final Identifier ANGLE_PACKET = new Identifier(Createrailwaysignal.MOD_ID, "flexi_track_angle");

    public static final FlexiTrackBlock BLOCK = Registry.register(Registries.BLOCK, ID,
            new FlexiTrackBlock(AbstractBlock.Settings.create()
                    .mapColor(MapColor.IRON_GRAY)
                    .strength(0.8f)
                    .sounds(BlockSoundGroup.METAL)
                    .nonOpaque()
                    .pistonBehavior(PistonBehavior.BLOCK)));

    public static final FlexiTrackItem ITEM = Registry.register(Registries.ITEM, ID,
            new FlexiTrackItem(BLOCK, new Item.Settings()));

    private static final List<BlockEntityType<FlexiTrackBlockEntity>> BLOCK_ENTITY_TYPES = new ArrayList<>();

    public static final BlockEntityType<FlexiTrackBlockEntity> BLOCK_ENTITY = registerBlockEntity(ID, BLOCK);

    private FlexiTrackContent() {
    }

    private static BlockEntityType<FlexiTrackBlockEntity> registerBlockEntity(Identifier id, FlexiTrackBlock block) {
        BlockEntityType<FlexiTrackBlockEntity> type = Registry.register(Registries.BLOCK_ENTITY_TYPE, id,
                FabricBlockEntityTypeBuilder.create(FlexiTrackBlockEntity::new, block).build());
        block.setBlockEntityType(type);
        BLOCK_ENTITY_TYPES.add(type);
        return type;
    }

    public static List<BlockEntityType<FlexiTrackBlockEntity>> getBlockEntityTypes() {
        return List.copyOf(BLOCK_ENTITY_TYPES);
    }

    public static FlexiTrackItem registerVariant(Identifier id, TrackMaterial material) {
        FlexiTrackBlock block = Registry.register(Registries.BLOCK, id,
                new FlexiTrackBlock(AbstractBlock.Settings.copy(material.getBlock()), material));
        FlexiTrackItem item = Registry.register(Registries.ITEM, id,
                new FlexiTrackItem(block, new Item.Settings()));
        registerBlockEntity(id, block);
        return item;
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ANGLE_PACKET, (server, player, handler, buf, responseSender) -> {
            boolean locked = buf.readBoolean();
            float angle = buf.readFloat();
            server.execute(() -> FlexiAngles.setLocked(player.getUuid(), locked ? angle : null));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                FlexiAngles.setLocked(handler.player.getUuid(), null));
    }
}
