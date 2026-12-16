package gg.moonflower.etched.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Simple JSON backed configuration. Field names are kept from the original config screen layout.
 */
public class EtchedConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class BooleanValue {
        private boolean value;

        public BooleanValue(boolean value) {
            this.value = value;
        }

        public boolean get() {
            return this.value;
        }

        public void set(boolean value) {
            this.value = value;
        }
    }

    public static class StringValue {
        private String value;

        public StringValue(String value) {
            this.value = value;
        }

        public String get() {
            return this.value;
        }

        public void set(String value) {
            this.value = value;
        }
    }

    public static class Client {
        public final BooleanValue forceStereo = new BooleanValue(false);
        public final BooleanValue smoothParrotAnimation = new BooleanValue(true);
        /**
         * Endpoint used to turn YouTube links into direct audio URLs. See the README for the contract.
         */
        public final StringValue youtubeResolver = new StringValue("");
        /**
         * Optional bearer token sent to the YouTube resolver.
         */
        public final StringValue youtubeResolverToken = new StringValue("");
        /**
         * How the token is sent: {@code api-key} (cobalt v10), {@code bearer} or {@code none}.
         */
        public final StringValue youtubeResolverTokenType = new StringValue("api-key");
        /**
         * Whether the built-in (local and public) resolvers should still be tried when
         * {@code youtubeResolver} fails.
         */
        public final BooleanValue youtubeResolverFallback = new BooleanValue(false);

        public void load(Path path) {
            JsonObject json = read(path);
            if (json == null) {
                this.write(path);
                return;
            }
            if (json.has("forceStereo")) this.forceStereo.set(json.get("forceStereo").getAsBoolean());
            if (json.has("smoothParrotAnimation")) this.smoothParrotAnimation.set(json.get("smoothParrotAnimation").getAsBoolean());
            if (json.has("youtubeResolver")) this.youtubeResolver.set(json.get("youtubeResolver").getAsString());
            if (json.has("youtubeResolverToken")) this.youtubeResolverToken.set(json.get("youtubeResolverToken").getAsString());
            if (json.has("youtubeResolverTokenType")) this.youtubeResolverTokenType.set(json.get("youtubeResolverTokenType").getAsString());
            if (json.has("youtubeResolverFallback")) this.youtubeResolverFallback.set(json.get("youtubeResolverFallback").getAsBoolean());
        }

        private void write(Path path) {
            JsonObject json = new JsonObject();
            json.addProperty("forceStereo", this.forceStereo.get());
            json.addProperty("smoothParrotAnimation", this.smoothParrotAnimation.get());
            json.addProperty("youtubeResolver", this.youtubeResolver.get());
            json.addProperty("youtubeResolverToken", this.youtubeResolverToken.get());
            json.addProperty("youtubeResolverTokenType", this.youtubeResolverTokenType.get());
            json.addProperty("youtubeResolverFallback", this.youtubeResolverFallback.get());
            EtchedConfig.write(path, json);
        }
    }

    public static class Server {
        public final BooleanValue useBoomboxMenu = new BooleanValue(false);
        public final BooleanValue useAlbumCoverMenu = new BooleanValue(false);

        public void load(Path path) {
            JsonObject json = read(path);
            if (json == null) {
                JsonObject defaults = new JsonObject();
                defaults.addProperty("useBoomboxMenu", this.useBoomboxMenu.get());
                defaults.addProperty("useAlbumCoverMenu", this.useAlbumCoverMenu.get());
                write(path, defaults);
                return;
            }
            if (json.has("useBoomboxMenu")) this.useBoomboxMenu.set(json.get("useBoomboxMenu").getAsBoolean());
            if (json.has("useAlbumCoverMenu")) this.useAlbumCoverMenu.set(json.get("useAlbumCoverMenu").getAsBoolean());
        }
    }

    private static void write(Path path, JsonObject json) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(json));
        } catch (IOException e) {
            Etched.LOGGER.warn("Failed to write config {}", path, e);
        }
    }

    private static JsonObject read(Path path) {
        try {
            if (!Files.exists(path)) {
                return null;
            }
            return GSON.fromJson(Files.readString(path), JsonObject.class);
        } catch (IOException e) {
            Etched.LOGGER.warn("Failed to read config {}", path, e);
            return null;
        }
    }
}
