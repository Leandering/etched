package gg.moonflower.etched.client.sound;

import gg.moonflower.etched.api.record.TrackData;
import gg.moonflower.etched.api.sound.download.SoundDownloadSource;
import gg.moonflower.etched.api.sound.download.SoundSourceManager;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Client-side validation of direct audio links (and links of known sources such as YouTube).
 * Runs on the client so the server never needs to access the internet.
 */
public final class ClientUrlCheck {

    private static final Pattern CONTENT_TYPE_PATTERN = Pattern.compile("\\s*;\\s*");
    private static final Set<String> VALID_FORMATS = Set.of("audio/wav", "audio/x-wav", "audio/opus", "application/ogg", "audio/ogg", "audio/mpeg", "audio/mp3", "application/octet-stream", "application/binary");

    private ClientUrlCheck() {
    }

    public static void checkStatus(String url) throws IOException, URISyntaxException {
        // External sources such as YouTube do not serve audio at the link itself, so resolve it first.
        Optional<SoundDownloadSource> source = SoundSourceManager.getSource(url);
        if (source.isPresent()) {
            Collection<URL> resolved = source.get().resolveUrl(url, null, Proxy.NO_PROXY);
            if (resolved.isEmpty()) {
                throw new IOException("No audio was found for " + url);
            }
            checkDirectStatus(resolved.iterator().next());
            return;
        }

        checkDirectStatus(new URI(url).toURL());
    }

    private static void checkDirectStatus(URL uri) throws IOException {
        // Some hosts do not implement HEAD and answer 404/405 for it, so a HEAD request is only a fast
        // path: if it fails or reports a non-audio type, retry with a one-byte ranged GET, which every
        // regular file host supports.
        int code = -1;
        String message = null;
        String contentType = null;

        if (!"www.dropbox.com".equals(uri.getHost())) { // Hack for dropbox returning the wrong content type for head requests
            HttpURLConnection head = openConnection(uri, "HEAD", false);
            try {
                code = head.getResponseCode();
                message = head.getResponseMessage();
                contentType = head.getContentType();
            } finally {
                head.disconnect();
            }
        }

        if (code != HttpURLConnection.HTTP_OK || !isValidContentType(contentType)) {
            HttpURLConnection get = openConnection(uri, "GET", true);
            try {
                code = get.getResponseCode();
                message = get.getResponseMessage();
                contentType = get.getContentType();
            } finally {
                get.disconnect();
            }
        }

        if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
            throw new IOException(code + " " + message);
        }
        if (!isValidContentType(contentType)) {
            throw new IOException("Unsupported Content-Type: " + contentType);
        }
    }

    private static HttpURLConnection openConnection(URL url, String method, boolean ranged) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
        connection.setRequestMethod(method);
        connection.setInstanceFollowRedirects(true);
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        for (Map.Entry<String, String> entry : SoundDownloadSource.getDownloadHeaders().entrySet()) {
            connection.setRequestProperty(entry.getKey(), entry.getValue());
        }
        if (ranged) {
            connection.setRequestProperty("Range", "bytes=0-0");
        }
        return connection;
    }

    private static boolean isValidContentType(@Nullable String contentType) {
        if (contentType == null) {
            return false;
        }
        return VALID_FORMATS.contains(CONTENT_TYPE_PATTERN.split(contentType.toLowerCase(Locale.ROOT))[0]);
    }


}
