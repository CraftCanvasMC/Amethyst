package io.canvasmc.amethyst.fabric;

import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.mod.common.AmethystCommand;
import java.util.function.Predicate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;

public final class AmethystMod implements ModInitializer {
    private static final Identifier PERMISSION = Identifier.fromNamespaceAndPath("amethyst", "command");

    @Override
    public void onInitialize() {
        final FabricPlatform platform = new FabricPlatform();
        PlatformImplementation.set(platform);

        final Predicate<CommandSourceStack> permission =
            FabricLoader.getInstance().isModLoaded("fabric-permission-api-v1")
                ? PermissionPredicates.require(PERMISSION, PermissionLevel.ADMINS)
                : AmethystCommand.ADMINS;
        CommandRegistrationCallback.EVENT.register(
            (dispatcher, _, _) -> AmethystCommand.register(dispatcher, platform, permission)
        );
        ServerLifecycleEvents.SERVER_STARTING.register((_) -> platform.serverStarting());
        ServerLifecycleEvents.SERVER_STOPPING.register((_) -> platform.serverStopping());
    }
}
