package gg.moonflower.etched.client.sound;

import gg.moonflower.etched.api.record.AlbumCover;
import gg.moonflower.etched.api.record.PlayableRecord;
import gg.moonflower.etched.api.record.TrackData;
import gg.moonflower.etched.client.render.item.AlbumCoverItemRenderer;
import gg.moonflower.etched.client.sound.source.AudioSource;
import gg.moonflower.etched.common.component.AlbumCoverComponent;
import gg.moonflower.etched.common.component.MusicTrackComponent;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.CommonLevelAccessor;

import java.net.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Client-only half of {@link PlayableRecord}: turns a record stack into a sound instance or an album cover.
 * Kept out of the common class so dedicated servers never have to load client sound classes.
 */
public final class ClientPlayableRecord {

    private ClientPlayableRecord() {
    }

    /**
     * Checks to see if the local player is close enough to receive the record text.
     *
     * @param x The x position of the entity
     * @param y The y position of the entity
     * @param z The z position of the entity
     * @return Whether the player is within distance
     */
    public static boolean canShowMessage(double x, double y, double z) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null || player.distanceToSqr(x, y, z) <= 4096.0;
    }

    /**
     * Creates the sound for an entity with the default attenuation distance.
     */
    public static Optional<SoundInstance> createEntitySound(ItemStack stack, Entity entity, int track) {
        return createEntitySound(stack, entity, track, 16);
    }

    /**
     * Creates the sound for an entity.
     */
    public static Optional<SoundInstance> createEntitySound(ItemStack stack, Entity entity, int track, int attenuationDistance) {
        if (track < 0) {
            return Optional.empty();
        }

        Optional<Holder<JukeboxSong>> optional = JukeboxSong.fromStack(stack);
        if (optional.isPresent()) {
            if (track == 0) {
                JukeboxSong song = optional.get().value();
                if (entity.level().getBlockState(entity.blockPosition().above()).isAir() && canShowMessage(entity.getX(), entity.getY(), entity.getZ())) {
                    Minecraft.getInstance().gui.setNowPlaying(song.description());
                }
                // Stream local sounds so pause/resume can keep the exact playback position.
                return Optional.ofNullable(SoundTracker.getEtchedRecord(song.soundEvent().value().location().toString(), song.description(), entity, attenuationDistance, false));
            }
            track--;
        }

        MusicTrackComponent music = stack.get(EtchedComponents.MUSIC.get());
        if (music != null) {
            List<TrackData> tracks = music.tracks();
            if (track < tracks.size()) {
                TrackData trackData = tracks.get(track);
                return Optional.ofNullable(SoundTracker.getEtchedRecord(trackData.url(), trackData.getDisplayName(), entity, attenuationDistance, false));
            }
            track -= tracks.size();
        }

        AlbumCoverComponent albumCover = stack.get(EtchedComponents.ALBUM_COVER.get());
        if (albumCover != null) {
            for (ItemStack record : albumCover.getItems()) {
                Optional<SoundInstance> entitySound = createEntitySound(record, entity, track, attenuationDistance);
                if (entitySound.isPresent()) {
                    return entitySound;
                }
                track -= PlayableRecord.getTrackCount(entity.registryAccess(), record);
            }
        }

        return Optional.empty();
    }

    /**
     * Creates the sound for a block with the default attenuation distance.
     */
    public static Optional<SoundInstance> createBlockSound(ItemStack stack, CommonLevelAccessor level, BlockPos pos, int track) {
        return createBlockSound(stack, level, pos, track, 16);
    }

    /**
     * Creates the sound for a block.
     */
    public static Optional<SoundInstance> createBlockSound(ItemStack stack, CommonLevelAccessor level, BlockPos pos, int track, int attenuationDistance) {
        if (track < 0) {
            return Optional.empty();
        }

        Optional<Holder<JukeboxSong>> optional = JukeboxSong.fromStack(stack);
        if (optional.isPresent()) {
            if (track == 0) {
                JukeboxSong song = optional.get().value();
                return Optional.ofNullable(SoundTracker.getEtchedRecord(song.soundEvent().value().location().toString(), song.description(), level, pos, attenuationDistance, AudioSource.AudioFileType.FILE));
            }
            track--;
        }

        MusicTrackComponent music = stack.get(EtchedComponents.MUSIC.get());
        if (music != null) {
            List<TrackData> tracks = music.tracks();
            if (track < tracks.size()) {
                TrackData trackData = tracks.get(track);
                String url = trackData.url();
                return Optional.ofNullable(SoundTracker.getEtchedRecord(url, trackData.getDisplayName(), level, pos, attenuationDistance, AudioSource.AudioFileType.FILE));
            }
            track -= tracks.size();
        }

        AlbumCoverComponent albumCover = stack.get(EtchedComponents.ALBUM_COVER.get());
        if (albumCover != null) {
            for (ItemStack record : albumCover.getItems()) {
                Optional<SoundInstance> blockSound = createBlockSound(record, level, pos, track, attenuationDistance);
                if (blockSound.isPresent()) {
                    return blockSound;
                }
                track -= PlayableRecord.getTrackCount(level.registryAccess(), record);
            }
        }

        return Optional.empty();
    }

    /**
     * Retrieves the album cover for this item.
     */
    public static CompletableFuture<AlbumCover> getAlbumCover(ItemStack stack, Proxy proxy, ResourceManager resourceManager) {
        Optional<TrackData> album = PlayableRecord.getAlbum(stack);
        if (album.isPresent()) {
            return ClientSoundSources.resolveAlbumCover(album.get().url(), null, proxy, resourceManager);
        }

        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (resourceManager.getResource(key.withPath("models/" + AlbumCoverItemRenderer.FOLDER_NAME + "/" + key.getPath() + ".json")).isPresent()) {
            return CompletableFuture.completedFuture(AlbumCover.of(key.withPath(AlbumCoverItemRenderer.FOLDER_NAME + "/" + key.getPath())));
        }

        return CompletableFuture.completedFuture(AlbumCover.EMPTY);
    }
}
