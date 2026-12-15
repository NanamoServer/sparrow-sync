package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.momirealms.sparrow.sync.gui.page.SnapshotPage;
import net.momirealms.sparrow.sync.gui.page.SnapshotPagination;
import net.momirealms.sparrow.sync.player.PlayerIdentity;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.sync.snapshot.model.SnapshotMeta;
import net.momirealms.sparrow.sync.storage.SnapshotQuery;
import net.momirealms.sparrow.sync.util.ChatTextUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

// 查询指定玩家的数据库快照并输出分页文字列表.
public final class SnapshotListCommand extends AbstractSnapshotCommand {
    private static final DateTimeFormatter FULL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("MM.dd HH:mm").withZone(ZoneId.systemDefault());
    private static final int SERVER_NAME_LENGTH = 8; // 来源服显示上限, 包含末尾省略点, 单位为 Unicode 码点

    public SnapshotListCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "snapshot_list";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                .executes(context -> this.list(context, 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> this.list(context, IntegerArgumentType.getInteger(context, "page")))));
    }

    private int list(@NotNull CommandContext<CommandSourceStack> context, int page) {
        CommandSender sender = context.getSource().getSender();
        String name = StringArgumentType.getString(context, "player");
        this.withPlayer(sender, name, player -> this.finish(
                sender,
                new SnapshotPagination(this.plugin.storageProvider()).load(SnapshotQuery.of(player.uuid()), page - 1, SnapshotPagination.TEXT_PAGE_SIZE),
                result -> this.renderPage(sender, player, result)
        ));
        return Command.SINGLE_SUCCESS;
    }


    // ===== 聊天列表 =====
    // 显示宽度按当前页计算, 翻页和操作链接使用完整参数.

    private void renderPage(@NotNull CommandSender sender, @NotNull PlayerIdentity player, @NotNull SnapshotPage page) {
        Component identity = sender instanceof Player
                ? Component.text(player.name()).hoverEvent(Component.text(player.uuid().toString())).clickEvent(ClickEvent.copyToClipboard(player.uuid().toString()))
                : Component.text(player.name() + " (" + player.uuid() + ")");
        Component title = this.tr("snapshot.title", identity);
        Component panel = this.tr("header", title, Component.text(page.index() + 1), Component.text(page.count()), Component.text(page.total()));
        int size = page.content().size();
        // 根据本页短标识、保存原因和来源服的宽度计算补白, 让聊天框中的操作按钮纵向对齐.
        int rowWidth = 0;
        if (sender instanceof Player) {
            int[] widths = new int[size];
            for (int i = 0; i < size; i++) {
                widths[i] = this.rowWidth(page.content().get(i));
            }
            rowWidth = ChatTextUtils.alignedWidth(widths);
        }
        for (int i = 0; i < size; i++) {
            SnapshotMeta meta = page.content().get(i);
            String id = meta.id().toString();
            Component actions = Component.empty();
            if (sender instanceof Player) {
                actions = this.action(sender, "view", "snapshot_view", player.name() + " " + id, false, true);
            }
            actions = actions.append(Component.space()).append(this.action(sender, "delete", "snapshot_delete", id, true, true))
                    .append(Component.space()).append(this.action(sender, "json", "snapshot_export", "json " + id, false, true));
            String pinAction = meta.pinned() ? "unpin" : "pin";
            Component source = Component.text(meta.server());
            Component snapshotId = Component.text(id);
            if (sender instanceof Player) {
                // 显示短标识, 悬浮与复制保留完整信息; 命令参数始终使用完整 UUID.
                snapshotId = Component.text(id.substring(0, 8)).hoverEvent(this.tr("snapshot.hover", Component.text(meta.id().toString()), Component.text(meta.player().toString()),
                        Component.text(FULL_TIME.format(Instant.ofEpochMilli(meta.timestamp()))), Component.text(meta.cause().name()), Component.text(meta.server()),
                        this.tr(meta.pinned() ? "pinned_text" : "unpinned"), Component.text(meta.mcDataVersion()))).clickEvent(ClickEvent.copyToClipboard(id));
                source = Component.text(this.sourceName(meta.server())).hoverEvent(Component.text(meta.server())).clickEvent(ClickEvent.copyToClipboard(meta.server()));
                source = source.append(ChatTextUtils.padding(rowWidth - this.rowWidth(meta)));
            }
            Component row = this.tr("snapshot.row", snapshotId, Component.text((sender instanceof Player ? SHORT_TIME : FULL_TIME).format(Instant.ofEpochMilli(meta.timestamp()))),
                    Component.text(meta.cause().name()), source,
                    this.action(sender, pinAction, "snapshot_" + pinAction, id, false, true), actions);
            panel = panel.append(Component.newline()).append(row);
        }
        if (size == 0) {
            panel = panel.append(Component.newline()).append(this.tr("empty"));
        }
        panel = panel.append(Component.newline()).append(this.navigation(sender, player.name(), page.index(), page.count()));
        this.feedback(sender, Component.translatable().key("command.panel.message"), panel);
    }

    // 计算影响操作按钮对齐的可变文本宽度, 单位为聊天字体像素.
    private int rowWidth(@NotNull SnapshotMeta meta) {
        return ChatTextUtils.width(meta.id().toString().substring(0, 8)) + ChatTextUtils.width(meta.cause().name()) + ChatTextUtils.width(this.sourceName(meta.server()));
    }

    // 将玩家可见的来源服名称限制为八个 Unicode 码点, 超出部分用三个点表示.
    @NotNull
    private String sourceName(@NotNull String server) {
        if (server.codePointCount(0, server.length()) <= SERVER_NAME_LENGTH) {
            return server;
        }
        return server.substring(0, server.offsetByCodePoints(0, SERVER_NAME_LENGTH - 3)) + "...";
    }
}
