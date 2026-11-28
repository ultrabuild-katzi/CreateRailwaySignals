package de.jannik.createrailwaysignal;


import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.item.TooltipModifier;
import de.jannik.createrailwaysignal.block.ModBlockEntityTypes;
import de.jannik.createrailwaysignal.block.ModBlocks;
import de.jannik.createrailwaysignal.block.BrSignBlockEntity;
import de.jannik.createrailwaysignal.block.BrSignBlock;
import de.jannik.createrailwaysignal.block.kilometer.ModKilometerContent;
import de.jannik.createrailwaysignal.commands.CreaterailwayCommands;
import de.jannik.createrailwaysignal.config.RailwaySignalConfigs;
//import de.jannik.createrailwaysignal.compat.create.TrainLightCompat;
import de.jannik.createrailwaysignal.item.ModItemGroup;
import de.jannik.createrailwaysignal.item.ModItems;
import de.jannik.createrailwaysignal.train.FindTrainNetwork;
import net.createmod.catnip.lang.FontHelper;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.util.math.Direction;

public class Createrailwaysignal implements ModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("createrailwaysignal");
    public static final String MOD_ID = "createrailwaysignal";

    public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID)
            .defaultCreativeTab(ModItemGroup.CREATE_RAILWAY_SIGNAL_GROUP_KEY)
            .setTooltipModifierFactory(item ->
                    new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                            .andThen(TooltipModifier.mapNull(KineticStats.create(item)))
            );

    public static final Identifier TRADITIONAL_SOUND_ID = Identifier.of(MOD_ID, "traditional");
    public static SoundEvent TRADITIONAL_SOUND_EVENT = SoundEvent.of(TRADITIONAL_SOUND_ID);

    public static final Identifier ELECTRIC_SOUND_ID = Identifier.of(MOD_ID, "electric");
    public static SoundEvent ELECTRIC_SOUND_EVENT = SoundEvent.of(ELECTRIC_SOUND_ID);

    public static final Identifier MODERN_SOUND_ID = Identifier.of(MOD_ID, "modern");
    public static SoundEvent MODERN_SOUND_EVENT = SoundEvent.of(MODERN_SOUND_ID);

    // Network identifiers for brsign
    public static final Identifier BR_SIGN_OPEN = new Identifier(MOD_ID, "brsign_open");
    public static final Identifier BR_SIGN_UPDATE = new Identifier(MOD_ID, "brsign_update");
    public static final Identifier BR_SIGN_ROTATE = new Identifier(MOD_ID, "brsign_rotate");

    // Network identifiers for the track cant (banking) tool
    public static final Identifier TRACK_CANT_OPEN = new Identifier(MOD_ID, "track_cant_open");
    public static final Identifier TRACK_CANT_DATA = new Identifier(MOD_ID, "track_cant_data");
    public static final Identifier TRACK_CANT_APPLY = new Identifier(MOD_ID, "track_cant_apply");
    public static final Identifier TRACK_EMBANKMENT = new Identifier(MOD_ID, "track_embankment");

    public static MinecraftServer server;

    @Override
    public void onInitialize() {
        ModItemGroup.registerItemGroups();
        ModBlocks.registerModBlocks();
        ModItems.registerModItems();
        ModBlockEntityTypes.initialize();
        CreaterailwayCommands.register();
        RailwaySignalConfigs.register();
        ModItems.registerModItems();
        ModKilometerContent.register();
        de.jannik.createrailwaysignal.flexi.FlexiTrackContent.register();
//        TrainLightCompat.register();
        LOGGER.info("Initialized mod");
        REGISTRATE.register();

        boolean realismLoaded = de.jannik.createrailwaysignal.compat.realism.RealismCompat.isLoaded();
        LOGGER.info("Create Realism compat: Realism {} loaded{}", realismLoaded ? "is" : "is not",
                realismLoaded
                        ? net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("realism")
                                .map(c -> " (version " + c.getMetadata().getVersion().getFriendlyString() + ")")
                                .orElse("")
                        : " - ETCS speed-limit integration disabled");


        Registry.register(Registries.SOUND_EVENT, Createrailwaysignal.TRADITIONAL_SOUND_ID, TRADITIONAL_SOUND_EVENT);
        Registry.register(Registries.SOUND_EVENT, Createrailwaysignal.ELECTRIC_SOUND_ID, ELECTRIC_SOUND_EVENT);
        Registry.register(Registries.SOUND_EVENT, Createrailwaysignal.MODERN_SOUND_ID, MODERN_SOUND_EVENT);


        ServerWorldEvents.LOAD.register((server, world) -> {
            Createrailwaysignal.server = server;
            LOGGER.info("Server registered");
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            de.jannik.createrailwaysignal.commands.BoatFlyCommand.register(dispatcher);
        });

        FindTrainNetwork.registerServer();
        de.jannik.createrailwaysignal.track.TrackEmbankmentNetworking.register();

        // Register server-side receiver to accept sign text updates from client
        ServerPlayNetworking.registerGlobalReceiver(BR_SIGN_UPDATE, (server, player, handler, buf, responseSender) -> {
            var pos = buf.readBlockPos();
            var text = buf.readString(32767);
            int width = buf.readInt();
            server.execute(() -> {
                if (player.getWorld().getBlockEntity(pos) instanceof BrSignBlockEntity be) {
                    be.setText(text);
                    be.setWidth(width);
                    be.sync();
                }
            });
        });

        // Register server-side receiver to accept rotation requests from client GUI
        ServerPlayNetworking.registerGlobalReceiver(BR_SIGN_ROTATE, (server, player, handler, buf, responseSender) -> {
            var pos = buf.readBlockPos();
            int horiz = buf.readInt();
            server.execute(() -> {
                var world = player.getWorld();
                var state = world.getBlockState(pos);
                if (state.getBlock() instanceof BrSignBlock) {
                    Direction dir = Direction.fromHorizontal(horiz);
                    var newState = state.with(BrSignBlock.FACING, dir);
                    // use flag 3 to notify clients and update comparators
                    world.setBlockState(pos, newState, 3);
                    // if there's a block entity, ask it to sync as well
                    var be = world.getBlockEntity(pos);
                    if (be instanceof BrSignBlockEntity brBe) brBe.sync();
                }
            });
        });

        // Track cant tool: client asks which curve was targeted, we answer with current/auto values
        ServerPlayNetworking.registerGlobalReceiver(TRACK_CANT_OPEN, (server, player, handler, buf, responseSender) -> {
            var ownerPos = buf.readBlockPos();
            var targetPos = buf.readBlockPos();
            server.execute(() -> de.jannik.createrailwaysignal.util.TrackCantNetworking.handleOpen(player, ownerPos, targetPos));
        });

        // Track cant tool: client commits a chosen cant value (mm) to the targeted curve
        ServerPlayNetworking.registerGlobalReceiver(TRACK_CANT_APPLY, (server, player, handler, buf, responseSender) -> {
            var ownerPos = buf.readBlockPos();
            var targetPos = buf.readBlockPos();
            float cantMm = buf.readFloat();
            boolean leanRight = buf.readBoolean();
            server.execute(() -> de.jannik.createrailwaysignal.util.TrackCantNetworking.handleApply(player, ownerPos, targetPos, cantMm, leanRight));
        });
    }
}