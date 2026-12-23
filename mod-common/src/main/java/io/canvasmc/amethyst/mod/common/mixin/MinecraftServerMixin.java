package io.canvasmc.amethyst.mod.common.mixin;

import io.canvasmc.amethyst.mod.common.Worlds;
import io.canvasmc.amethyst.hooks.HookSession;
import io.canvasmc.amethyst.hooks.ProfilerHooks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {

    @Shadow
    private boolean waitingForNextTick;

    @Unique
    private long amethyst$tasksStart;

    @Inject(method = "processPacketsAndTick", at = @At("HEAD"))
    private void amethyst$tickStart(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.tickStart(0L, null, System.nanoTime());
        }
    }

    @Inject(method = "processPacketsAndTick", at = @At("RETURN"))
    private void amethyst$tickEnd(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session == null) {
            return;
        }

        final long now = System.nanoTime();
        session.tickEnd(0L, null, now);
        if (session.snapshotDue(now)) {
            Worlds.snapshot((MinecraftServer) (Object) this, session.timeline());
        }
    }

    @Inject(method = "waitUntilNextTick", at = @At("HEAD"))
    private void amethyst$tasksStart(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            amethyst$tasksStart = System.nanoTime();
            session.tasksStart(0L, amethyst$tasksStart);
        }
    }

    @Inject(method = "waitUntilNextTick", at = @At("RETURN"))
    private void amethyst$tasksEnd(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session != null && amethyst$tasksStart != 0L) {
            session.tasksEnd(0L, null, amethyst$tasksStart, System.nanoTime());
        }

        amethyst$tasksStart = 0L;
    }

    @Inject(method = "waitForTasks", at = @At("HEAD"))
    private void amethyst$sleep(final CallbackInfo ci) {
        amethyst$tasksEnd(ci);
    }

    @Inject(method = "waitForTasks", at = @At("RETURN"))
    private void amethyst$wake(final CallbackInfo ci) {
        if (waitingForNextTick) {
            amethyst$tasksStart(ci);
        }
    }
}
