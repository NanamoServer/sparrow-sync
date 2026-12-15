package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotImportResult;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class SnapshotImportCommand extends AbstractSnapshotCommand {
    public SnapshotImportCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_import";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("file", StringArgumentType.greedyString())
                .suggests(SnapshotFileSuggestions.OUTPUT)
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    String file = StringArgumentType.getString(context, "file");
                    this.finish(sender, this.plugin.snapshotService().importFile(file), result -> {
                        switch (result) {
                            case SnapshotImportResult.Imported imported -> this.snapshotFeedback(sender, "imported", "", imported.snapshotId(), "");
                            case SnapshotImportResult.InvalidFile ignored -> this.snapshotFeedback(sender, "invalid_file", "", null, "");
                            case SnapshotImportResult.Failed ignored -> this.snapshotFeedback(sender, "failed", "", null, "");
                        }
                    });
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
