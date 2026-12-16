package gg.moonflower.etched.common.sound.download;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.moonflower.etched.api.record.TrackData;
import gg.moonflower.etched.api.sound.download.SoundDownloadSource;
import gg.moonflower.etched.api.util.DownloadProgressListener;
import gg.moonflower.etched.core.Etched;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.packs.resources.ResourceManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plays YouTube videos by asking a resolver for a direct audio URL.
 *
 * <p>YouTube does not expose plain audio files, so the video link is forwarded to a resolver. The
 * resolver configured in {@code etched-client.json} ({@code youtubeResolver}) always wins; when it is
 * empty a few public cobalt-compatible instances are tried. A resolver receives the video page URL
 * (as the {@code url} query parameter for GET or in the JSON body for POST) and answers with a direct
 * MP3 / OGG / WAV URL, optionally with {@code title}, {@code artist} and {@code thumbnail}.</p>
 */
public class YoutubeSource implements SoundDownloadSource {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final Component BRAND = Component.translatable("sound_source." + Etched.MOD_ID + ".youtube").withStyle(style -> style.withColor(TextColor.fromRgb(0xFF0000)));
    private static final Pattern VIDEO_PATTERN = Pattern.compile("^(?:https?://)?(?:www\\.|m\\.|music\\.)?(?:youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|embed/|live/|v/)|youtu\\.be/)([A-Za-z0-9_-]{11})");
    private static final long CACHE_TIME = 120_000L;

    /**
     * Cobalt-compatible instances used when no resolver is configured. They are only a convenience:
     * any of them can be replaced by setting {@code youtubeResolver}.
     */
    /**
     * Resolver started by {@code tools/youtube-resolver} on the player's own machine.
     */
    private static final String[] LOCAL_RESOLVERS = {
            "http://127.0.0.1:8899/resolve",
            "http://localhost:8899/resolve"
    };

    private static final String[] PUBLIC_RESOLVERS = {
            "https://cobalt-api.kwiatekmiki.com/",
            "https://cobalt-backend.canine.tools/",
            "https://co.eepy.today/",
            "https://cobalt-api.ayo.tf/",
            "https://cobalt.255x.ru/",
            "https://cobalt-api.timeded.com/"
    };

    private final Map<String, Resolved> cache = new ConcurrentHashMap<>();

    private record Resolved(long time, String audio, String title, String artist, String thumbnail) {
    }

    /**
     * @param url The URL to inspect
     * @return The eleven character YouTube video id or {@code null} if the URL is not a YouTube video
     */
    public static @Nullable String getVideoId(String url) {
        Matcher matcher = VIDEO_PATTERN.matcher(url.trim());
        return matcher.find() ? matcher.group(1) : null;
    }

    private static @Nullable String findString(JsonObject json, String... keys) {
        for (String key : keys) {
            if (json.has(key) && json.get(key).isJsonPrimitive()) {
                String value = json.get(key).getAsString();
                if (!value.isBlank() && !"null".equals(value)) {
                    return value;
                }
            }
        }
        for (String wrapper : new String[]{"data", "result", "response", "audio"}) {
            if (json.has(wrapper) && json.get(wrapper).isJsonObject()) {
                String value = findString(json.getAsJsonObject(wrapper), keys);
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private static HttpURLConnection open(String endpoint, Proxy proxy, @Nullable DownloadProgressListener progressListener, Component status, boolean post) throws IOException {
        if (progressListener != null) {
            progressListener.progressStartRequest(status);
        }

        URL target;
        try {
            target = new URI(endpoint).toURL();
        } catch (java.net.URISyntaxException e) {
            throw new IOException("Invalid resolver URL: " + endpoint, e);
        }

        HttpURLConnection connection = (HttpURLConnection) target.openConnection(proxy);
        connection.setInstanceFollowRedirects(true);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(20_000);
        connection.setRequestMethod(post ? "POST" : "GET");
        connection.setRequestProperty("Accept", "application/json, text/plain, audio/*");
        for (Map.Entry<String, String> entry : SoundDownloadSource.getDownloadHeaders().entrySet()) {
            connection.setRequestProperty(entry.getKey(), entry.getValue());
        }
        String token = Etched.CLIENT_CONFIG.youtubeResolverToken.get();
        if (token != null && !token.isBlank()) {
            String tokenType = Etched.CLIENT_CONFIG.youtubeResolverTokenType.get();
            if ("api-key".equalsIgnoreCase(tokenType)) {
                connection.setRequestProperty("Authorization", "Api-Key " + token);
            } else if (!"none".equalsIgnoreCase(tokenType)) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
        }
        if (post) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
        }
        return connection;
    }

    private static String readBody(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        }
    }

    private static @Nullable String parseAudio(JsonObject json, @Nullable HttpURLConnection connection) {
        String status = findString(json, "status");
        if ("error".equals(status)) {
            return null;
        }
        String audio = findString(json, "url", "audio_url", "link", "download", "stream");
        if (audio == null && connection != null && "redirect".equals(status)) {
            audio = connection.getURL().toString();
        }
        if (audio != null && !audio.startsWith("http")) {
            return null;
        }
        return audio;
    }

    private Resolved resolveWithGet(String endpoint, String watchUrl, String id, @Nullable DownloadProgressListener listener, Proxy proxy) throws IOException {
        String separator = endpoint.contains("?") ? "&" : "?";
        HttpURLConnection connection = open(endpoint + separator + "url=" + URLEncoder.encode(watchUrl, StandardCharsets.UTF_8), proxy, listener, Component.translatable("sound_source." + Etched.MOD_ID + ".youtube.requesting"), false);
        try {
            int response = connection.getResponseCode();
            if (response != HttpURLConnection.HTTP_OK) {
                throw new IOException(endpoint + " returned " + response + " " + connection.getResponseMessage());
            }
            String body = readBody(connection.getInputStream());
            String contentType = connection.getContentType();
            String audio = null;
            JsonObject json = null;
            if (body.startsWith("{")) {
                json = JsonParser.parseString(body).getAsJsonObject();
                audio = parseAudio(json, connection);
            } else if (body.startsWith("http://") || body.startsWith("https://")) {
                audio = body.split("\\s+")[0];
            } else if (contentType != null && contentType.toLowerCase().startsWith("audio/")) {
                audio = connection.getURL().toString();
            }
            if (audio == null) {
                throw new IOException(endpoint + " returned no audio URL");
            }
            return this.finish(id, audio, json, proxy);
        } finally {
            connection.disconnect();
        }
    }

    private Resolved resolveWithPost(String endpoint, String watchUrl, String id, @Nullable DownloadProgressListener listener, Proxy proxy) throws IOException {
        HttpURLConnection connection = open(endpoint, proxy, listener, Component.translatable("sound_source." + Etched.MOD_ID + ".youtube.requesting"), true);
        try {
            JsonObject request = new JsonObject();
            request.addProperty("url", watchUrl);
            request.addProperty("downloadMode", "audio");
            request.addProperty("audioFormat", "mp3");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(request.toString().getBytes(StandardCharsets.UTF_8));
            }

            int response = connection.getResponseCode();
            if (response != HttpURLConnection.HTTP_OK) {
                throw new IOException(endpoint + " returned " + response + " " + connection.getResponseMessage());
            }

            String body = readBody(connection.getInputStream());
            if (!body.startsWith("{")) {
                throw new IOException(endpoint + " returned an unexpected response");
            }
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            String audio = parseAudio(json, connection);
            if (audio == null) {
                String status = findString(json, "status");
                String code = null;
                if (json.has("error") && json.get("error").isJsonObject()) {
                    code = findString(json.getAsJsonObject("error"), "code");
                }
                throw new IOException(endpoint + " could not resolve the video" + (status != null ? " (" + status + ")" : "") + (code != null ? ": " + code : ""));
            }
            return this.finish(id, audio, json, proxy);
        } finally {
            connection.disconnect();
        }
    }

    private Resolved finish(String id, String audio, @Nullable JsonObject json, Proxy proxy) {
        String title = json != null ? findString(json, "title", "name") : null;
        String artist = json != null ? findString(json, "artist", "uploader", "author", "channel") : null;
        String thumbnail = json != null ? findString(json, "thumbnail", "thumbnail_url", "cover", "image") : null;

        if (title == null || artist == null || thumbnail == null) {
            JsonObject oembed = this.fetchOembed(id, proxy);
            if (oembed != null) {
                if (title == null) {
                    title = findString(oembed, "title");
                }
                if (artist == null) {
                    artist = findString(oembed, "author_name");
                }
            }
        }

        if (thumbnail == null) {
            thumbnail = "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
        }
        if (title == null) {
            title = "YouTube " + id;
        }
        if (artist == null) {
            artist = "YouTube";
        }
        return new Resolved(System.currentTimeMillis(), audio, title, artist, thumbnail);
    }

    private Resolved resolve(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException {
        String id = getVideoId(url);
        if (id == null) {
            throw new IOException("Not a YouTube video link: " + url);
        }

        Resolved cached = this.cache.get(id);
        if (cached != null && System.currentTimeMillis() - cached.time() < CACHE_TIME) {
            return cached;
        }

        String watchUrl = "https://www.youtube.com/watch?v=" + id;
        String configured = Etched.CLIENT_CONFIG.youtubeResolver.get();
        boolean hasConfigured = configured != null && !configured.isBlank();
        IOException lastError = null;

        if (hasConfigured) {
            try {
                Resolved resolved = this.resolveWithGet(configured, watchUrl, id, progressListener, proxy);
                this.cache.put(id, resolved);
                return resolved;
            } catch (Exception e) {
                lastError = e instanceof IOException io ? io : new IOException(e);
                LOGGER.warn("YouTube resolver {} (GET) failed: {}", configured, e.getMessage());
            }
            try {
                Resolved resolved = this.resolveWithPost(configured, watchUrl, id, progressListener, proxy);
                this.cache.put(id, resolved);
                return resolved;
            } catch (Exception e) {
                lastError = e instanceof IOException io ? io : new IOException(e);
                LOGGER.warn("YouTube resolver {} (POST) failed: {}", configured, e.getMessage());
            }
        }

        if (hasConfigured && !Etched.CLIENT_CONFIG.youtubeResolverFallback.get()) {
            IOException error = lastError != null ? lastError : new IOException("YouTube resolver is not available");
            LOGGER.warn("YouTube: could not resolve {} - {}", url, error.getMessage());
            throw error;
        }

        for (String endpoint : LOCAL_RESOLVERS) {
            try {
                Resolved resolved = this.resolveWithGet(endpoint, watchUrl, id, progressListener, proxy);
                this.cache.put(id, resolved);
                return resolved;
            } catch (Exception ignored) {
                // The local resolver is optional, no need to spam the log when it is not running.
            }
            try {
                Resolved resolved = this.resolveWithPost(endpoint, watchUrl, id, progressListener, proxy);
                this.cache.put(id, resolved);
                return resolved;
            } catch (Exception ignored) {
            }
        }

        for (String endpoint : PUBLIC_RESOLVERS) {
            try {
                Resolved resolved = this.resolveWithPost(endpoint, watchUrl, id, progressListener, proxy);
                this.cache.put(id, resolved);
                return resolved;
            } catch (Exception e) {
                lastError = e instanceof IOException io ? io : new IOException(e);
                LOGGER.warn("Public YouTube resolver {} failed: {}", endpoint, e.getMessage());
            }
        }

        IOException error = lastError != null ? lastError : new IOException("YouTube: no resolver is available");
        LOGGER.warn("YouTube: could not resolve {} - {}", url, error.getMessage());
        throw error;
    }

    private @Nullable JsonObject fetchOembed(String id, Proxy proxy) {
        try {
            String url = "https://www.youtube.com/oembed?url=" + URLEncoder.encode("https://www.youtube.com/watch?v=" + id, StandardCharsets.UTF_8) + "&format=json";
            HttpURLConnection connection = open(url, proxy, null, Component.empty(), false);
            try {
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    return null;
                }
                return JsonParser.parseString(readBody(connection.getInputStream())).getAsJsonObject();
            } finally {
                connection.disconnect();
            }
        } catch (Exception e) {
            LOGGER.debug("Failed to load YouTube metadata for {}", id, e);
            return null;
        }
    }

    @Override
    public Collection<URL> resolveUrl(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException {
        return List.of(URI.create(this.resolve(url, progressListener, proxy).audio()).toURL());
    }

    @Override
    public Collection<TrackData> resolveTracks(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy) throws IOException {
        Resolved resolved = this.resolve(url, progressListener, proxy);
        return List.of(new TrackData(url, resolved.artist(), Component.literal(resolved.title())));
    }

    @Override
    public Optional<String> resolveAlbumCover(String url, @Nullable DownloadProgressListener progressListener, Proxy proxy, ResourceManager resourceManager) throws IOException {
        return Optional.of(this.resolve(url, progressListener, proxy).thumbnail());
    }

    @Override
    public boolean isValidUrl(String url) {
        return getVideoId(url) != null;
    }

    @Override
    public boolean isTemporary(String url) {
        return true;
    }

    @Override
    public String getApiName() {
        return "YouTube";
    }

    @Override
    public Optional<Component> getBrandText(String url) {
        return Optional.of(BRAND);
    }
}
