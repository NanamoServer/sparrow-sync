package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.snapshot.local.SnapshotFiles;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotExportResult;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.UUID;

public final class SnapshotExportCommand extends AbstractSnapshotCommand {
    public SnapshotExportCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_export";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("format", StringArgumentType.word())
                .suggests((context, suggestions) -> {
                    for (SnapshotFiles.Format format : SnapshotFiles.Format.values()) {
                        String name = format.name().toLowerCase(Locale.ROOT);
                        if (name.startsWith(suggestions.getRemainingLowerCase())) {
                            suggestions.suggest(name);
                        }
                    }
                    return suggestions.buildFuture();
                })
                .then(Commands.argument("id", ArgumentTypes.uuid()).executes(this::export)));
    }

    private int export(@NotNull CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSender sender = context.getSource().getSender();
        UUID snapshotId = context.getArgument("id", UUID.class);
        String input = StringArgumentType.getString(context, "format");
        SnapshotFiles.Format format;
        try {
            format = SnapshotFiles.Format.valueOf(input.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalidFormat) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().create();
        }
        this.finish(sender, this.plugin.snapshotService().export(snapshotId, format), result -> {
            switch (result) {
                case SnapshotExportResult.Exported exported -> this.snapshotFeedback(sender, "exported", "", exported.snapshotId(), exported.path());
                case SnapshotExportResult.NotFound ignored -> this.snapshotFeedback(sender, "not_found", "", snapshotId, "");
            }
        });
        return Command.SINGLE_SUCCESS;
    }
}
