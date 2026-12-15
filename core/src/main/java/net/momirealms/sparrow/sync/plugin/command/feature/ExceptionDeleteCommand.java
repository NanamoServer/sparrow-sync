package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class ExceptionDeleteCommand extends CommandFeature {
    public ExceptionDeleteCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "exception_delete";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("file", StringArgumentType.greedyString())
                .suggests(SnapshotFileSuggestions.EXCEPTION)
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    String file = StringArgumentType.getString(context, "file");
                    this.delete(sender, file);
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private void delete(@NotNull CommandSender sender, @NotNull String file) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return this.plugin.snapshotService().files().deleteException(file);
            } catch (IOException failure) {
                throw new CompletionException(failure);
            }
        }, this.plugin.scheduler().async()).whenComplete((deleted, failure) -> {
            if (failure != null) {
                this.plugin.logger().warn(TranslationManager.console("log.command.snapshot_failed", "exception delete"), failure);
                this.feedback(sender, MessageConstants.COMMAND_QUERY_FAILED);
            } else {
                this.feedback(sender, Component.translatable().key(deleted ? "command.exception.deleted" : "command.exception.not_found"), Component.text(file));
            }
        });
    }
}
