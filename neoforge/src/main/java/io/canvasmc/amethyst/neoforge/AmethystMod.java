package io.canvasmc.amethyst.neoforge;

import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.mod.common.AmethystCommand;
import java.lang.reflect.Proxy;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.handler.NeoPermissionProviderCheck;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.jspecify.annotations.Nullable;

@Mod("amethyst")
public final class AmethystMod {

    private static final PermissionNode<Boolean> PERMISSION =
        new PermissionNode<>("amethyst", "command", PermissionTypes.BOOLEAN, resolver());

    public AmethystMod() {
        final NeoForgePlatform platform = new NeoForgePlatform();
        PlatformImplementation.set(platform);

        NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes.class, (event) -> event.addNodes(PERMISSION));
        NeoForge.EVENT_BUS.addListener(
            RegisterCommandsEvent.class,
            (event) -> AmethystCommand.register(event.getDispatcher(), permission())
        );
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, (_) -> platform.serverStarting());
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, (_) -> platform.serverStopping());
    }

    // neo changed its perms api in 26.4.1 (why bruh) so we have to use reflection to make it work for >=26.1
    @SuppressWarnings("unchecked")
    private static PermissionNode.PermissionResolver<Boolean> resolver() {
        return (PermissionNode.PermissionResolver<Boolean>) Proxy.newProxyInstance(
            AmethystMod.class.getClassLoader(),
            new Class<?>[]{PermissionNode.PermissionResolver.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "resolve" -> admin(args[0]);
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> "amethyst:command resolver";
            }
        );
    }

    private static boolean admin(
        @Nullable
        final Object player
    ) {
        return player instanceof ServerPlayer server
            ? server.permissions().hasPermission(Permissions.COMMANDS_ADMIN)
            : player instanceof PermissionSetSupplier supplier
                && supplier.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }

    private static Predicate<CommandSourceStack> permission() {
        try {
            return new NeoPermissionProviderCheck<>((source) -> PermissionAPI.getPermission(source, PERMISSION));
        } catch (final NoClassDefFoundError _) {
            final ArtifactVersion minecraft =
                ModList.get().getModContainerById("minecraft").orElseThrow().getModInfo().getVersion();
            return minecraft.compareTo(new DefaultArtifactVersion("26.4")) >= 0
                ? AmethystCommand.ADMINS
                : AmethystMod::permitted;
        }
    }

    private static boolean permitted(final CommandSourceStack source) {
        final ServerPlayer player = source.getPlayer();
        return player == null ? AmethystCommand.ADMINS.test(source) : PermissionAPI.getPermission(player, PERMISSION);
    }
}
