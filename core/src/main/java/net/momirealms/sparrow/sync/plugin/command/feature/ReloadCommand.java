package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public final class ReloadCommand extends CommandFeature {
    public ReloadCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "reload";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            if (this.plugin.isReloading()) {
                this.feedback(sender, MessageConstants.COMMAND_RELOAD_TOO_FAST);
                return 0;
            }
            this.plugin.reloadPlugin(this.plugin.scheduler().async(), task -> this.plugin.scheduler().platform().run(task))
                    .thenAcceptAsync(result -> {
                        if (!result.success()) {
                            this.feedback(sender, MessageConstants.COMMAND_RELOAD_CONFIG_FAILURE);
                            return;
                        }
                        this.feedback(
                                sender,
                                MessageConstants.COMMAND_RELOAD_CONFIG_SUCCESS,
                                Component.text(result.asyncTime() + result.syncTime()),
                                Component.text(result.asyncTime()),
                                Component.text(result.syncTime())
                        );
                    }, this.plugin.scheduler().async());
            return Command.SINGLE_SUCCESS;
        });
    }
}
