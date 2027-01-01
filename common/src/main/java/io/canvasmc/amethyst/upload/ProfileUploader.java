package io.canvasmc.amethyst.upload;

import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.config.AmethystConfig;
import io.canvasmc.amethyst.config.ConfigLoader;
import io.canvasmc.amethyst.proto.StopReason;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ProfileUploader {

    private ProfileUploader() {
    }

    public static ProfileOutcome finish(
        final PlatformImplementation platform,
        final Path report,
        final StopReason reason
    ) {
        final AmethystConfig config;
        try {
            config = ConfigLoader.load(platform.configDirectory());
        } catch (final RuntimeException thrown) {
            AmethystUtils.LOGGER.warn("Couldn't read the config, profile {} is kept", report.getFileName(), thrown);
            return new ProfileOutcome.Saved(report, "the config couldn't be read");
        }

        final String version = platform.profilerVersion();
        final String userAgent = version.isEmpty()
            ? "Amethyst (" + platform.name() + ")"
            : "Amethyst/" + version + " (" + platform.name() + ")";
        return finish(config, userAgent, report, reason);
    }

    static ProfileOutcome finish(
        final AmethystConfig config,
        final String userAgent,
        final Path report,
        final StopReason reason
    ) {
        if (!config.autoUpload()
            || reason == StopReason.STOP_REASON_SHUTDOWN
            || reason == StopReason.STOP_REASON_RECOVERED) {
            return new ProfileOutcome.Saved(report, null);
        }

        final URI url;
        try {
            url = config.viewerLink(new NoodleClient(config, userAgent).upload(report));
        } catch (final UploadException thrown) {
            AmethystUtils.LOGGER.warn("Couldn't upload profile {}: {}", report.getFileName(), thrown.getMessage());
            return new ProfileOutcome.Saved(report, thrown.getMessage());
        } catch (final RuntimeException thrown) {
            // a key that isnt a valid path lands here too
            AmethystUtils.LOGGER.warn("Couldn't upload profile {}", report.getFileName(), thrown);
            return new ProfileOutcome.Saved(report, "something went wrong, check the log");
        }

        try {
            Files.deleteIfExists(report);
        } catch (final IOException ioe) {
            AmethystUtils.LOGGER.warn("Couldn't delete {} after its upload: {}", report, ioe.getMessage());
        }

        return new ProfileOutcome.Uploaded(url);
    }
}
