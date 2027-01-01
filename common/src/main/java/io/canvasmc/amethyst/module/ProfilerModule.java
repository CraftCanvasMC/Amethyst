package io.canvasmc.amethyst.module;

import io.canvasmc.amethyst.proto.Body;

/**
 * One kind of data a profile collects next to the samples, written once per {@link Part}
 *
 * @author dueris
 */
public interface ProfilerModule {
    String id();

    default void start(final ModuleContext context) {
    }

    default void sample(final ModuleContext context, final long nanoTime) {
    }

    default void stop(final ModuleContext context) {
    }

    void write(final ModuleContext context, final Part part, final Body.Builder out);

    default void close(final ModuleContext context) {
    }
}
