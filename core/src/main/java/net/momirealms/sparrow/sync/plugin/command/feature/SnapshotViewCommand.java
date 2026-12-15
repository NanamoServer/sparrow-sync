package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import net.momirealms.sparrow.sync.gui.SnapshotDetailGui;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.ui.window.Window;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SnapshotViewCommand extends AbstractSnapshotCommand {
    public SnapshotViewCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_view";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.requires(source -> source.getSender() instanceof Player)
                .then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                        .then(Commands.argument("id", ArgumentTypes.uuid()).executes(context -> {
                            Player viewer = (Player) context.getSource().getSender();
                            String name = StringArgumentType.getString(context, "player");
                            UUID id = context.getArgument("id", UUID.class);
                            this.finish(
                                    viewer,
                                    CompletableFuture.supplyAsync(() -> new SnapshotDetailGui(this.plugin, viewer, name, id, null, null).build(), this.plugin.scheduler().async())
                                            .thenCompose(Window::open),
                                    result -> {}
                            );
                            return Command.SINGLE_SUCCESS;
                        })));
    }
}
