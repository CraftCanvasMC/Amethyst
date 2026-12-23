package io.canvasmc.amethyst.mod.common.mixin;

import io.canvasmc.amethyst.mod.common.Worlds;
import io.canvasmc.amethyst.hooks.HookSession;
import io.canvasmc.amethyst.hooks.ProfilerHooks;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void amethyst$tickStart(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            final Worlds.World world = Worlds.of((ServerLevel) (Object) this);
            session.tickStart(world.handle(), world.name(), System.nanoTime());
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void amethyst$tickEnd(final CallbackInfo ci) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            final Worlds.World world = Worlds.of((ServerLevel) (Object) this);
            session.worldTickEnd(world.handle(), world.name(), System.nanoTime());
        }
    }
}
