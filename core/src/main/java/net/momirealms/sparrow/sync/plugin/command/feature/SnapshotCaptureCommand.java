package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.momirealms.sparrow.sync.player.PlayerIdentity;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.sync.snapshot.model.SaveCause;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotCaptureResult;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SnapshotCaptureCommand extends AbstractSnapshotCommand {
    public SnapshotCaptureCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_capture";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                .executes(context -> this.capture(context.getSource().getSender(), StringArgumentType.getString(context, "player"))));
    }

    private int capture(@NotNull CommandSender sender, @NotNull String name) {
        Player local = Bukkit.getPlayerExact(name);
        CompletableFuture<SnapshotCaptureResult> capture;
        if (local != null) {
            capture = this.plugin.snapshotService().capture(local, SaveCause.COMMAND);
        } else {
            // 实时采集从全服在线名单取得玩家 UUID 和目标服.
            Optional<PlayerIdentity> player = this.plugin.playerDirectory().cached(name);
            Optional<String> server = this.plugin.playerDirectory().server(name);
            capture = player.isPresent() && server.isPresent()
                    ? this.plugin.remoteSnapshotManager().capture(server.get(), player.get().uuid(), SaveCause.COMMAND)
                    : CompletableFuture.completedFuture(SnapshotCaptureResult.OFFLINE);
        }
        this.finish(sender, capture, result -> {
            UUID snapshotId = result instanceof SnapshotCaptureResult.Captured(UUID id) ? id : null;
            String key = switch (result) {
                case SnapshotCaptureResult.Captured ignored -> "captured";
                case SnapshotCaptureResult.Offline ignored -> "offline";
                case SnapshotCaptureResult.Cancelled ignored -> "cancelled";
                case SnapshotCaptureResult.Failed ignored -> "failed";
                case SnapshotCaptureResult.Unavailable ignored -> "unavailable";
            };
            this.snapshotFeedback(sender, key, name, snapshotId, "");
        });
        return Command.SINGLE_SUCCESS;
    }
}
