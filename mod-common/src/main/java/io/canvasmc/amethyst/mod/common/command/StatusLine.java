package io.canvasmc.amethyst.mod.common.command;

import io.canvasmc.amethyst.profile.Profile;

@FunctionalInterface
public interface StatusLine<S> {
    Text now(final Profile profile, final S source);
}
