package io.canvasmc.amethyst.upload;

import org.jspecify.annotations.Nullable;

public final class UploadException extends Exception {

    @Nullable
    private final String code;

    public UploadException(@Nullable final String code, final String message, @Nullable final Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    @Nullable
    public String code() {
        return code;
    }
}
