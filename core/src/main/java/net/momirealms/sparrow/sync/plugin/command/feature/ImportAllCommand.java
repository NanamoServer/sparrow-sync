package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class ImportAllCommand extends AbstractDumpCommand {
    public ImportAllCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "import_all";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("file", StringArgumentType.greedyString())
                .suggests(SnapshotFileSuggestions.DUMP)
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    String file = StringArgumentType.getString(context, "file");
                    this.run(sender, dump -> dump.importFile(file));
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
