package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.proto.Metadata;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import static io.canvasmc.amethyst.mod.common.command.Feedback.DIM;
import static io.canvasmc.amethyst.mod.common.command.Feedback.ELLIPSIS;
import static io.canvasmc.amethyst.mod.common.command.Feedback.PRIMARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.line;
import static io.canvasmc.amethyst.mod.common.command.Feedback.text;

// keep this abstract so that we can avoid basically duplicating this class
public final class StopCommand implements Subcommand {

    public static final StopCommand STOP = new StopCommand(false);
    public static final StopCommand CANCEL = new StopCommand(true);

    private final boolean cancel;

    private StopCommand(final boolean cancel) {
        this.cancel = cancel;
    }

    public static Profile running() throws CommandSyntaxException {
        final Profile profile = Profile.active();
        if (profile == null) {
            throw Feedback.fail("No profile is running");
        }

        return profile;
    }

    @Override
    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal(this.cancel ? "cancel" : "stop").executes((context) -> {
            final Profile profile = running();
            final String doing = this.cancel ? "Cancelling" : "Saving";
            if (profile.stopping()) {
                throw Feedback.fail("The profile is already stopping");
            }

            Feedback.reply(context.getSource(), line(false, text(doing, PRIMARY), text(ELLIPSIS, DIM)), true);

            if (this.cancel) {
                profile.cancel();
            }
            else {
                profile.stop(Metadata.StopReason.STOP_REASON_COMMAND);
            }

            return Command.SINGLE_SUCCESS;
        }).build();
    }
}
