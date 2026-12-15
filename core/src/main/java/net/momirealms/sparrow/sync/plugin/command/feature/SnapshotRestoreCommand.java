package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotRestoreResult;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SnapshotRestoreCommand extends AbstractSnapshotCommand {
    public SnapshotRestoreCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_restore";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                .then(Commands.argument("id", ArgumentTypes.uuid())
                        .executes(context -> {
                            this.restore(context.getSource().getSender(), StringArgumentType.getString(context, "player"), context.getArgument("id", UUID.class));
                            return Command.SINGLE_SUCCESS;
                        })));
    }

    // 在线玩家由持有会话的服务器恢复, 离线玩家直接更新持久化数据.
    private void restore(@NotNull CommandSender sender, @NotNull String name, @NotNull UUID snapshotId) {
        this.withPlayer(sender, name, player -> {
            Player local = Bukkit.getPlayer(player.uuid());
            CompletableFuture<SnapshotRestoreResult> restore;
            if (local != null) {
                restore = this.plugin.snapshotService().restore(local, snapshotId);
            } else {
                Optional<String> server = this.plugin.playerDirectory().server(player.name());
                // 命令明确选择远程恢复或离线写入, 远程失败沿回执返回.
                restore = server.map(s -> this.plugin.remoteSnapshotManager().restore(s, player.uuid(), snapshotId))
                        .orElseGet(() -> this.plugin.snapshotService().restoreOffline(player, snapshotId));
            }
            this.finish(sender, restore, result -> {
                UUID reportedId = switch (result) {
                    case SnapshotRestoreResult.Restored saved -> saved.snapshotId();
                    case SnapshotRestoreResult.RestoredOffline saved -> saved.snapshotId();
                    default -> snapshotId;
                };
                String key = switch (result) {
                    case SnapshotRestoreResult.Restored ignored -> "restored";
                    case SnapshotRestoreResult.RestoredOffline ignored -> "restored_offline";
                    case SnapshotRestoreResult.NotFound ignored -> "not_found";
                    case SnapshotRestoreResult.WrongPlayer ignored -> "wrong_player";
                    case SnapshotRestoreResult.Offline ignored -> "offline";
                    case SnapshotRestoreResult.Cancelled ignored -> "cancelled";
                    case SnapshotRestoreResult.Failed ignored -> "failed";
                    case SnapshotRestoreResult.Unavailable ignored -> "unavailable";
                };
                this.snapshotFeedback(sender, key, name, reportedId, "");
            });
        });
    }
}
