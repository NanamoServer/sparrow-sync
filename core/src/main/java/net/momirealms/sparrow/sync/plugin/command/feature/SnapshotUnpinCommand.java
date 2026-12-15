package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotUnpinResult;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class SnapshotUnpinCommand extends AbstractSnapshotCommand {
    public SnapshotUnpinCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_unpin";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("id", ArgumentTypes.uuid())
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    UUID snapshotId = context.getArgument("id", UUID.class);
                    this.finish(sender, this.plugin.snapshotService().unpin(snapshotId), result -> {
                        String key = switch (result) {
                            case SnapshotUnpinResult.Unpinned ignored -> "unpinned";
                            case SnapshotUnpinResult.Unchanged ignored -> "unchanged";
                            case SnapshotUnpinResult.NotFound ignored -> "not_found";
                        };
                        this.snapshotFeedback(sender, key, "", snapshotId, "");
                    });
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
