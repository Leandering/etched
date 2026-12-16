package gg.moonflower.etched.client.sound;

import gg.moonflower.etched.api.record.AlbumCover;
import gg.moonflower.etched.api.sound.download.SoundDownloadSource;
import gg.moonflower.etched.api.sound.download.SoundSourceManager;
import gg.moonflower.etched.api.util.DownloadProgressListener;
import gg.moonflower.etched.client.AlbumCoverCache;
import gg.moonflower.etched.client.sound.source.AudioSource;
import gg.moonflower.etched.client.sound.source.RawAudioSource;
import gg.moonflower.etched.client.sound.source.StreamingAudioSource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Client half of {@link SoundSourceManager}: turns URLs into playable audio sources and album covers.
 */
public final class ClientSoundSources {

    private static final Logger LOGGER = LogManager.getLogger();

    private ClientSoundSources() {
    }

    /**
     * Retrieves an {@link AudioSource} from the specified URL.
     *
     * @param url      The URL to retrieve
     * @param listener The listener for events
     * @param proxy    The connection proxy
     * @return A future for the source
     */
    public static CompletableFuture<AudioSource> getAudioSource(String url, @Nullable DownloadProgressListener listener, Proxy proxy, AudioSource.AudioFileType type) {
        Optional<SoundDownloadSource> sourceOptional = SoundSourceManager.getSource(url);
        if (sourceOptional.isEmpty()) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return new RawAudioSource(new URI(url).toURL(), listener, false, type);
                } catch (Throwable t) {
                    throw new CompletionException("Failed to download audio: " + url, t);
                }
            }, Util.nonCriticalIoPool());
        }

        SoundDownloadSource source = sourceOptional.get();
        return CompletableFuture.supplyAsync(() -> {
            try {
                Collection<URL> urls = source.resolveUrl(url, listener, proxy);
                if (urls.isEmpty()) {
                    throw new IOException("No audio data was found at the source!");
                }
                if (urls.size() == 1) {
                    return new RawAudioSource(urls.iterator().next(), listener, source.isTemporary(url), type);
                }
                return new StreamingAudioSource(urls.toArray(URL[]::new), listener, source.isTemporary(url), type);
            } catch (Throwable t) {
                throw new CompletionException("Failed to connect to " + source.getApiName() + " API", t);
            }
        }, Util.nonCriticalIoPool());
    }

    /**
     * Resolves the album cover from an external source.
     *
     * @param url            The URL to get the cover from
     * @param listener       The listener for events
     * @param proxy          The connection proxy
     * @param resourceManager The resource manager
     * @return A future for the cover
     */
    public static CompletableFuture<AlbumCover> resolveAlbumCover(String url, @Nullable DownloadProgressListener listener, Proxy proxy, ResourceManager resourceManager) {
        Optional<SoundDownloadSource> sourceOptional = SoundSourceManager.getSource(url);
        if (sourceOptional.isEmpty()) {
            return CompletableFuture.completedFuture(AlbumCover.EMPTY);
        }

        SoundDownloadSource source = sourceOptional.get();
        return CompletableFuture.supplyAsync(() -> {
            try {
                Optional<String> coverUrl = source.resolveAlbumCover(url, listener, proxy, resourceManager);
                return coverUrl.map(AlbumCoverCache::requestResource).orElseGet(() -> CompletableFuture.completedFuture(AlbumCover.EMPTY));
            } catch (Throwable t) {
                LOGGER.error("Failed to connect to {} API", source.getApiName(), t);
                return CompletableFuture.completedFuture(AlbumCover.EMPTY);
            }
        }, Util.nonCriticalIoPool()).thenCompose(future -> future);
    }
}
