package io.canvasmc.amethyst.upload;

import java.net.URI;
import java.nio.file.Path;
import org.jspecify.annotations.Nullable;

public sealed interface ProfileOutcome {

    record Uploaded(URI url) implements ProfileOutcome {
    }

    record Saved(
        Path file,
        @Nullable
        String uploadError
    ) implements ProfileOutcome {
    }

}
