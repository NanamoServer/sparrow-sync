package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.player.component.PlayerSession;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.sync.plugin.configuration.PluginConfig;
import net.momirealms.sparrow.sync.plugin.configuration.ServerConfig;
import net.momirealms.sparrow.sync.plugin.dependency.DependencyVersions;
import net.momirealms.sparrow.sync.snapshot.model.SnapshotMeta;
import net.momirealms.sparrow.sync.storage.StorageType;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public final class StatusCommand extends AbstractSnapshotCommand {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX").withZone(ZoneId.systemDefault());

    private final StorageType storageType;
    private final String serverId;

    public StatusCommand(@NotNull SparrowSync plugin) {
        super(plugin);
        this.storageType = PluginConfig.database$type();
        this.serverId = ServerConfig.serverId();
    }

    @NotNull
    @Override
    public String id() {
        return "status";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.executes(context -> {
            this.showSystem(context.getSource().getSender());
            return Command.SINGLE_SUCCESS;
        });
        builder.then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    String name = StringArgumentType.getString(context, "player");
                    this.withPlayer(sender, name, player -> this.showPlayer(sender, player.name(), player.uuid()));
                    return Command.SINGLE_SUCCESS;
                }));
    }


    // ===== 状态展示 =====
    // 系统状态直接读取当前节点, 玩家状态合并会话锁和最近一次快照.

    private void showSystem(@NotNull CommandSender sender) {
        this.feedback(
                sender,
                MessageConstants.COMMAND_STATUS_SYSTEM,
                Component.text(this.plugin.pluginVersion()),
                Component.text(DependencyVersions.PROJECT_VERSION),
                Component.text(this.serverId),
                Component.text(switch (this.storageType) {
                    case MONGODB -> "MongoDB";
                    case MYSQL -> "MySQL";
                    case MARIADB -> "MariaDB";
                    case POSTGRESQL -> "PostgreSQL";
                }),
                this.plugin.redisConnector().available() ? MessageConstants.COMMAND_CONNECTED.asComponent() : MessageConstants.COMMAND_DISCONNECTED.asComponent(),
                Component.text(this.plugin.playerExecutor().workerCount()),
                Component.text(this.plugin.playerExecutor().pendingTasks()),
                Component.text(this.plugin.playerManager().size()),
                Component.text(this.plugin.playerExecutor().failureCount())
        );
    }

    private void showPlayer(@NotNull CommandSender sender, @NotNull String input, @NotNull UUID player) {
        CompletableFuture<Component> holder = this.query(
                this.plugin.sessionLock().holder(player),
                value -> value.<Component>map(lock -> Component.text(lock.serverId())).orElseGet(MessageConstants.COMMAND_STATUS_NO_LOCK::asComponent),
                "lock " + player
        );
        CompletableFuture<Component> latest = this.query(
                this.plugin.storageProvider().listRecentSnapshots(player, 1),
                metas -> {
                    if (metas.isEmpty()) return MessageConstants.COMMAND_STATUS_NO_SNAPSHOT.asComponent();
                    SnapshotMeta meta = metas.getFirst();
                    return ((TranslatableComponent) MessageConstants.COMMAND_STATUS_SNAPSHOT.asComponent()).arguments(
                            Component.text(meta.id().toString().substring(0, 8))
                                    .hoverEvent(Component.text(meta.id().toString()))
                                    .clickEvent(ClickEvent.copyToClipboard(meta.id().toString())),
                            Component.text(TIMESTAMP.format(Instant.ofEpochMilli(meta.timestamp()))),
                            Component.text(meta.cause().name()),
                            Component.text(meta.server()),
                            meta.pinned() ? MessageConstants.COMMAND_PINNED.asComponent() : MessageConstants.COMMAND_UNPINNED.asComponent()
                    );
                },
                "snapshot " + player
        );
        holder.thenAcceptBoth(latest, (lock, snapshot) -> {
            PlayerSession local = this.plugin.playerManager().find(player);
            Component state = local == null ? MessageConstants.COMMAND_STATUS_NO_SESSION.asComponent() : Component.text(local.getPhase());
            this.feedback(
                    sender,
                    MessageConstants.COMMAND_STATUS_PLAYER,
                    Component.text(local == null ? input : local.playerName())
                            .hoverEvent(Component.text(player.toString()))
                            .clickEvent(ClickEvent.copyToClipboard(player.toString())),
                    Component.text(player.toString()),
                    state,
                    lock,
                    snapshot
            );
        });
    }


    // ===== 独立查询 =====
    // 锁和快照分别限时, 其中一项失败时另一项仍可展示.

    @NotNull
    private <T> CompletableFuture<Component> query(@NotNull CompletableFuture<T> query, @NotNull Function<T, Component> display, @NotNull String label) {
        return query.orTimeout(5, TimeUnit.SECONDS).handle((value, failure) -> {
            if (failure != null) {
                this.plugin.logger().warn(TranslationManager.console("log.command.status_query_failed", label), failure);
                return MessageConstants.COMMAND_STATUS_UNKNOWN.asComponent();
            }
            return display.apply(value);
        });
    }
}
