package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.gui.SnapshotDetailGui;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.snapshot.data.DataKey;
import net.momirealms.sparrow.sync.snapshot.local.SnapshotFiles;
import net.momirealms.sparrow.sync.snapshot.model.SnapshotMeta;
import net.momirealms.sparrow.sync.snapshot.operation.SnapshotDetailResult;
import net.momirealms.sparrow.ui.window.Window;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

// 查看本服异常快照, 玩家进入快照菜单, 控制台接收文字详情.
public final class ExceptionViewCommand extends AbstractSnapshotCommand {
    private static final DateTimeFormatter FULL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX").withZone(ZoneId.systemDefault());

    public ExceptionViewCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "exception_view";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("file", StringArgumentType.greedyString())
                .executes(context -> {
                    this.view(context.getSource().getSender(), StringArgumentType.getString(context, "file"));
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private void view(@NotNull CommandSender sender, @NotNull String file) {
        if (sender instanceof Player viewer) {
            this.finish(
                    viewer,
                    CompletableFuture.supplyAsync(() -> new SnapshotDetailGui(this.plugin, viewer, "", null, file, null).build(), this.plugin.scheduler().async())
                            .thenCompose(Window::open),
                    result -> {}
            );
            return;
        }
        this.finish(sender, this.plugin.snapshotService().details().loadException(file), archive -> {
            if (archive.result() instanceof SnapshotDetailResult.Failed(Throwable failure)) {
                this.plugin.logger().warn(TranslationManager.console("log.command.snapshot_failed", this.id()), failure);
            }
            this.renderArchive(sender, archive);
        });
    }


    // ===== 控制台详情 =====
    // 保留完整文件路径和 UUID, 分别展示头文件摘要和正文读取结果.

    private void renderArchive(@NotNull CommandSender sender, @NotNull SnapshotDetailResult.Archive archive) {
        SnapshotFiles.ExceptionEntry entry = archive.entry();
        SnapshotMeta meta = entry.informationAvailable() ? entry.header().meta() : null;
        Component time = meta == null ? this.tr("unknown_time") : Component.text(FULL_TIME.format(Instant.ofEpochMilli(meta.timestamp())));
        Component player = this.tr("unknown_player");
        if (meta != null) {
            String name = entry.header().playerName() == null ? meta.player().toString() : entry.header().playerName();
            player = Component.text(name + " (" + meta.player() + ")");
        }
        // 分别显示异常快照头文件与异常快照数据的状态, 头文件损坏时仍提供路径和删除入口.
        Component status = this.tr("exception.head_" + entry.headStatus().name().toLowerCase(Locale.ROOT));
        if (!entry.informationAvailable() && entry.headStatus() == SnapshotFiles.HeadStatus.AVAILABLE) {
            status = this.tr("exception.information_missing");
        }
        status = status.append(Component.space()).append(this.tr(entry.bodyPresent() ? "exception.body_unchecked" : "exception.body_missing"));
        Component actions = this.action(sender, "view", "exception_view", entry.path(), false, true)
                .append(Component.space()).append(this.action(sender, "delete", "exception_delete", entry.path(), true, true));
        Component panel = this.tr("exception.detail", Component.text(entry.path())).append(Component.newline())
                .append(this.tr("exception.row", Component.text(entry.path()), time, player, Component.text(entry.category()),
                        meta == null ? this.tr("unknown_server") : Component.text(meta.server()), status, actions));
        // 类型体量来自头文件摘要, 正文状态与头文件是否可读分别显示.
        if (entry.summary() != null) {
            panel = panel.append(Component.newline()).append(this.tr("exception.type_count", Component.text(entry.summary().size())));
            for (Map.Entry<DataKey, Integer> type : entry.summary().entrySet()) {
                panel = panel.append(Component.newline()).append(this.tr(type.getValue() < 0 ? "exception.type_unknown" : "exception.type",
                        Component.text(type.getKey().asString()), Component.text(type.getValue())));
            }
        } else {
            panel = panel.append(Component.newline()).append(this.tr("exception.summary_unavailable"));
        }
        Component result = switch (archive.result()) {
            case SnapshotDetailResult.Overview ignored -> this.tr(entry.bodyPresent() ? "exception.body_unchecked" : "exception.source_only");
            case SnapshotDetailResult.Ready ready -> {
                SnapshotMeta contents = ready.snapshot().meta();
                yield this.tr("exception.readable", this.tr("snapshot.hover", Component.text(contents.id().toString()), Component.text(contents.player().toString()),
                        Component.text(FULL_TIME.format(Instant.ofEpochMilli(contents.timestamp()))), Component.text(contents.cause().name()), Component.text(contents.server()),
                        this.tr(contents.pinned() ? "pinned_text" : "unpinned"), Component.text(contents.mcDataVersion())));
            }
            case SnapshotDetailResult.NotFound ignored -> this.tr("exception.body_missing");
            case SnapshotDetailResult.Invalid invalid -> this.tr("exception.invalid", Component.text(invalid.reason().name()), Component.text(invalid.detail()));
            case SnapshotDetailResult.Failed ignored -> this.tr("exception.failed");
        };
        this.feedback(sender, Component.translatable().key("command.panel.message"), panel.append(Component.newline()).append(result));
    }
}
