package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.momirealms.sparrow.sync.gui.SnapshotListGui;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.ui.window.Window;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class GuiCommand extends AbstractSnapshotCommand {
    public GuiCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "gui";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.requires(source -> source.getSender() instanceof Player)
                .then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                        .executes(context -> {
                            Player viewer = (Player) context.getSource().getSender();
                            this.open(viewer, StringArgumentType.getString(context, "player"));
                            return Command.SINGLE_SUCCESS;
                        }));
    }

    private void open(@NotNull Player viewer, @NotNull String name) {
        this.finish(viewer, this.plugin.playerDirectory().resolve(name), found -> {
            if (found.isEmpty()) {
                this.feedback(viewer, MessageConstants.COMMAND_GUI_PLAYER_NOT_FOUND);
                return;
            }
            this.finish(
                    viewer,
                    CompletableFuture.supplyAsync(() -> new SnapshotListGui(this.plugin, viewer, found.get().name()).build(), this.plugin.scheduler().async())
                            .thenCompose(Window::open),
                    result -> {}
            );
        });
    }
}
