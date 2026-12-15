package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.momirealms.sparrow.sync.gui.EnderseeMenu;
import net.momirealms.sparrow.sync.gui.InvseeMenu;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.player.component.PlayerSession;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import net.momirealms.sparrow.sync.plugin.command.argument.LocalPlayerArgument;
import net.momirealms.sparrow.ui.window.Window;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class InventorySeeCommand extends CommandFeature {
    private final boolean enderChest;

    public InventorySeeCommand(@NotNull SparrowSync plugin, boolean enderChest) {
        super(plugin);
        this.enderChest = enderChest;
    }

    @NotNull
    @Override
    public String id() {
        return this.enderChest ? "ender_see" : "inv_see";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.requires(source -> source.getSender() instanceof Player)
                .then(Commands.argument("player", LocalPlayerArgument.INSTANCE)
                        .executes(context -> this.open((Player) context.getSource().getSender(), StringArgumentType.getString(context, "player"))));
    }

    private int open(@NotNull Player viewer, @NotNull String name) {
        Player target = Bukkit.getPlayerExact(name);
        PlayerSession session = target == null ? null : this.plugin.playerManager().find(target.getUniqueId());
        if (session == null || !session.isActive()) {
            this.feedback(viewer, MessageConstants.COMMAND_INVENTORY_SEE_PLAYER_OFFLINE);
            return 0;
        }
        if (target.getUniqueId().equals(viewer.getUniqueId())) {
            this.feedback(viewer, MessageConstants.COMMAND_INVENTORY_SEE_SELF);
            return 0;
        }
        CompletableFuture<Window.OpenResult> opening = this.enderChest ? new EnderseeMenu(target).open(viewer) : new InvseeMenu(target).open(viewer);
        opening.whenComplete((result, failure) -> {
            if (failure != null) {
                this.plugin.logger().warn(TranslationManager.console("log.command.inventory_see_failed", this.id()), failure);
                this.feedback(viewer, MessageConstants.COMMAND_INVENTORY_SEE_OPEN_FAILED);
            }
        });
        return Command.SINGLE_SUCCESS;
    }
}