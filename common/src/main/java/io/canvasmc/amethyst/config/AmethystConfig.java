package io.canvasmc.amethyst.config;

import java.net.URI;
import org.jspecify.annotations.Nullable;

public record AmethystConfig(
    URI workerUrl,
    URI viewerUrl,
    @Nullable
    String token,
    boolean autoUpload
) {
    public static final AmethystConfig DEFAULT = new AmethystConfig(
        URI.create("https://noodle.canvasmc.io"),
        URI.create("https://amethyst.canvasmc.io"),
        null,
        true
    );

    /**
     * @return where the viewer opens the profile with this key
     */
    public URI viewerLink(final String key) {
        final String base = viewerUrl.toString();
        return URI.create(base.endsWith("/") ? base + key : base + "/" + key);
    }
}
