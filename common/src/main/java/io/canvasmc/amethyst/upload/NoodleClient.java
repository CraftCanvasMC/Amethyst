package io.canvasmc.amethyst.upload;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.canvasmc.amethyst.config.AmethystConfig;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import org.jspecify.annotations.Nullable;

public final class NoodleClient {

    public static final String REPORT_MEDIA_TYPE = "application/x-amethyst-report";

    private static final String PATH = "v1/profiles";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10L);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60L);

    private static final long MAX_ANSWER = 64L * 1024L;
    private static final int MAX_MESSAGE = 200;

    private final AmethystConfig config;
    private final String userAgent;
    private final HttpClient client;

    public NoodleClient(final AmethystConfig config, final String userAgent) {
        this.config = config;
        this.userAgent = userAgent;
        this.client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            // a redirect would carry the token to wherever it points
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    // answers the key the profile is stored under
    public String upload(final Path report) throws UploadException {
        final HttpRequest request = request(report);
        final HttpResponse.BodyHandler<String> answerHandler = HttpResponse.BodyHandlers.limiting(
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8),
            MAX_ANSWER
        );
        final HttpResponse<String> response;
        try {
            response = client.send(request, answerHandler);
        } catch (final HttpConnectTimeoutException thrown) {
            throw new UploadException(null, "the server couldn't be reached", thrown);
        } catch (final HttpTimeoutException thrown) {
            throw new UploadException(null, "the server took too long", thrown);
        } catch (final IOException thrown) {
            throw new UploadException(null, "the server couldn't be reached", thrown);
        } catch (final InterruptedException thrown) {
            Thread.currentThread().interrupt();
            throw new UploadException(null, "the upload was interrupted", thrown);
        }

        final int status = response.statusCode();
        final JsonObject answer = json(response.body());
        if (status == 201) {
            final String key = string(answer, "key");
            if (key != null && !key.isBlank()) {
                return key;
            }

            throw new UploadException(null, "the server answered with something unreadable (status 201)", null);
        }

        final String code = string(answer, "error");
        final String message = string(answer, "message");
        if (code != null && message != null && !message.isBlank()) {
            throw new UploadException(code, readable(message), null);
        }

        throw new UploadException(null, "the server answered with status " + status, null);
    }

    private HttpRequest request(final Path report) throws UploadException {
        final HttpRequest.BodyPublisher body;
        try {
            body = HttpRequest.BodyPublishers.ofFile(report);
        } catch (final FileNotFoundException thrown) {
            throw new UploadException(null, "the report file couldn't be read", thrown);
        }

        final String base = config.workerUrl().toString();
        final String target = base.endsWith("/") ? base + PATH : base + "/" + PATH;
        try {
            final HttpRequest.Builder out = HttpRequest.newBuilder(URI.create(target))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", REPORT_MEDIA_TYPE)
                .header("User-Agent", userAgent)
                .POST(body);

            final String token = config.token();
            if (token != null) {
                out.header("Authorization", "Bearer " + token);
            }

            return out.build();
        } catch (final IllegalArgumentException _) {
            // no cause, its message could hold the token
            throw new UploadException(null, "the noodle url or the token isn't valid", null);
        }
    }

    @Nullable
    private static JsonObject json(final String body) {
        try {
            final JsonElement parsed = JsonParser.parseString(body);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (final RuntimeException _) {
            return null;
        }
    }

    @Nullable
    private static String string(@Nullable final JsonObject object, final String key) {
        if (object == null) {
            return null;
        }

        final JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
            ? value.getAsString()
            : null;
    }

    // the message ends up in chat, so one short line
    private static String readable(final String message) {
        final String line = message.replaceAll("\\p{Cntrl}+", " ").strip();
        return line.length() > MAX_MESSAGE
            ? line.substring(0, MAX_MESSAGE) + "..."
            : line;
    }

}
