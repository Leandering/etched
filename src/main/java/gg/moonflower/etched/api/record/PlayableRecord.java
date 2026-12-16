package gg.moonflower.etched.api.record;

import gg.moonflower.etched.api.sound.download.SoundSourceManager;
import gg.moonflower.etched.common.component.AlbumCoverComponent;
import gg.moonflower.etched.common.component.MusicTrackComponent;
import gg.moonflower.etched.common.network.play.ClientboundPlayEntityMusicPacket;
import gg.moonflower.etched.core.Etched;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.world.item.JukeboxSong;

/**
 * Denotes an item as having the capability of being played as a record item.
 *
 * @author Ocelot
 * @since 2.0.0
 */
public final class PlayableRecord {

    private static final Component ALBUM = Component.translatable("item." + Etched.MOD_ID + ".etched_music_disc.album").withStyle(ChatFormatting.DARK_GRAY);

    private PlayableRecord() {
    }

    /**
     * Checks to see if the specified stack can be played.
     *
     * @param stack The stack to check
     * @return Whether that stack can play
     */
    public static boolean isPlayableRecord(ItemStack stack) {
        return stack.has(EtchedComponents.ALBUM_COVER.get()) || stack.has(EtchedComponents.MUSIC.get()) || stack.has(DataComponents.JUKEBOX_PLAYABLE);
    }

    /**
     * Sends a packet to the client notifying them to begin playing an entity record.
     *
     * @param entity  The entity playing the record
     * @param record  The record to play
     * @param restart Whether to restart the track from the beginning or start a new playback
     */
    public static void playEntityRecord(Entity entity, ItemStack record, boolean restart) {
        sendToPlayersTrackingEntityAndSelf(entity, new ClientboundPlayEntityMusicPacket(record.copy(), entity, restart, null));
    }

    /**
     * Sends a packet to the client notifying them to stop playing an entity record.
     *
     * @param entity The entity to stop playing records
     */
    public static void stopEntityRecord(Entity entity) {
        sendToPlayersTrackingEntityAndSelf(entity, new ClientboundPlayEntityMusicPacket(entity));
    }

    /**
     * Fabric replacement for NeoForge's {@code PacketDistributor#sendToPlayersTrackingEntityAndSelf}.
     */
    private static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        Set<ServerPlayer> players = new HashSet<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayer player) {
            players.add(player);
        }
        for (ServerPlayer player : players) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    /**
     * Builds the track metadata for a vanilla jukebox song. Vanilla formats the description as
     * "Artist - Title"; anything without a dash is attributed to Minecraft.
     *
     * <p>This replaces the old {@code JukeboxSongExt} mixin: 26.1 makes {@link JukeboxSong} a record
     * with public {@code soundEvent()} / {@code description()} accessors, so no mixin is needed.</p>
     */
    public static List<TrackData> getVanillaTracks(JukeboxSong song) {
        String id = song.soundEvent().value().location().toString();
        Component description = song.description();
        String[] parts = description.getString().split("-", 2);
        if (parts.length < 2) {
            return Collections.singletonList(new TrackData(id, "Minecraft", description));
        }
        return Collections.singletonList(new TrackData(id, parts[0].trim(), Component.literal(parts[1].trim()).withStyle(description.getStyle())));
    }

    /**
     * Retrieves the music for the specified stack.
     *
     * @param registries The registry instance to get data from
     * @param stack      The stack to check
     * @return The tracks on that record
     */
    public static List<TrackData> getTracks(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return Collections.emptyList();
        }

        List<TrackData> tracks = new ArrayList<>();
        Optional<Holder<JukeboxSong>> optional = JukeboxSong.fromStack(stack);
        if (optional.isPresent()) {
            tracks.addAll(getVanillaTracks(optional.get().value()));
        }

        MusicTrackComponent music = stack.get(EtchedComponents.MUSIC.get());
        if (music != null) {
            tracks.addAll(music.tracks());
        }

        AlbumCoverComponent albumCover = stack.get(EtchedComponents.ALBUM_COVER.get());
        if (albumCover != null) {
            for (ItemStack record : albumCover.getItems()) {
                tracks.addAll(getTracks(registries, record));
            }
        }
        return tracks;
    }

    /**
     * Retrieves the number of tracks on the specified stack.
     *
     * @param registries The registry instance to get data from
     * @param stack      The stack to check
     * @return The number of tracks on the record
     */
    public static int getTrackCount(HolderLookup.Provider registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        int tracks = 0;
        Optional<Holder<JukeboxSong>> optional = JukeboxSong.fromStack(stack);
        if (optional.isPresent()) {
            tracks += getVanillaTracks(optional.get().value()).size();
        }

        MusicTrackComponent music = stack.get(EtchedComponents.MUSIC.get());
        if (music != null) {
            tracks += music.tracks().size();
        }

        AlbumCoverComponent albumCover = stack.get(EtchedComponents.ALBUM_COVER.get());
        if (albumCover != null) {
            for (ItemStack record : albumCover.getItems()) {
                tracks += getTrackCount(registries, record);
            }
        }
        return tracks;
    }

    /**
     * Retrieves the album music for the specified stack.
     *
     * @param stack The stack to check
     * @return The album track on that record
     */
    public static Optional<TrackData> getAlbum(ItemStack stack) {
        TrackData album = stack.get(EtchedComponents.ALBUM.get());
        if (album != null) {
            return Optional.of(album);
        }

        MusicTrackComponent music = stack.get(EtchedComponents.MUSIC.get());
        if (music != null && !music.tracks().isEmpty()) {
            return Optional.of(music.tracks().getFirst());
        }

        return Optional.empty();
    }

    /**
     * Adds album information to the item tooltip.
     *
     * @param stack   The stack to get the album from
     * @param context The context for adding tooltip lines
     * @param adder   The consumer for tooltips
     */
    public static void addToTooltip(ItemStack stack, Item.TooltipContext context, Consumer<Component> adder) {
        getAlbum(stack).ifPresent(track -> {
            boolean album = getTrackCount(context.registries(), stack) > 1;
            adder.accept(track.getDisplayName().copy().withStyle(ChatFormatting.GRAY));
            SoundSourceManager.getBrandText(track.url())
                    .map(component -> {
                        if (album) {
                            return Component.literal("  ").append(component).append(" ").append(ALBUM);
                        } else {
                            return Component.literal("  ").append(component);
                        }
                    })
                    .ifPresentOrElse(adder, () -> {
                        if (album) {
                            adder.accept(ALBUM);
                        }
                    });
        });
    }
}
