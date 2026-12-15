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
import net.momirealms.sparrow.sync.gui.page.SnapshotPagination;
import net.momirealms.sparrow.sync.player.PlayerIdentity;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.argument.NetworkPlayerArgument;
import net.momirealms.sparrow.sync.snapshot.local.SnapshotFiles;
import net.momirealms.sparrow.sync.snapshot.model.SnapshotMeta;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// 查询本服异常快照索引并输出分页文字列表, 支持按玩家筛选.
public final class ExceptionListCommand extends AbstractSnapshotCommand {
    private static final DateTimeFormatter FULL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final int SERVER_NAME_LENGTH = 10; // 来源服显示上限, 包含末尾省略点, 单位为 Unicode 码点

    public ExceptionListCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "exception_list";
    }

    // ===== 筛选和分页 =====
    // 单独的数字按页码处理, 数字玩家名后面再跟页码时按玩家筛选.

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.executes(context -> this.show(context.getSource().getSender(), null, 1));
        builder.then(Commands.argument("player", NetworkPlayerArgument.INSTANCE)
                .executes(this::list)
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> this.show(context.getSource().getSender(), StringArgumentType.getString(context, "player"), IntegerArgumentType.getInteger(context, "page")))));
    }

    private int list(@NotNull CommandContext<CommandSourceStack> context) {
        String input = StringArgumentType.getString(context, "player");
        CommandSender sender = context.getSource().getSender();
        if (!input.matches("[+-]?[0-9]+")) return this.show(sender, input, 1);
        try {
            int page = Integer.parseInt(input);
            if (page > 0) return this.show(sender, null, page);
        } catch (NumberFormatException overflow) {
            // 超出整数范围与非正页码使用相同提示.
        }
        this.feedback(sender, Component.translatable().key("command.panel.invalid_page"));
        return 0;
    }

    private int show(@NotNull CommandSender sender, @Nullable String name, int page) {
        if (name == null) {
            this.load(sender, null, page);
        } else {
            this.withPlayer(sender, name, player -> this.load(sender, player, page));
        }
        return Command.SINGLE_SUCCESS;
    }

    private void load(@NotNull CommandSender sender, @Nullable PlayerIdentity player, int page) {
        this.finish(
                sender,
                this.plugin.snapshotService().listExceptions(player == null ? null : player.uuid(), null, page - 1, SnapshotPagination.TEXT_PAGE_SIZE),
                result -> this.renderPage(sender, player == null ? null : player.name(), result)
        );
    }


    // ===== 异常快照面板 =====
    // 列表只展示头文件和正文存在状态, 通过查看命令检查正文内容.

    private void renderPage(@NotNull CommandSender sender, @Nullable String player, @NotNull SnapshotFiles.ExceptionPage page) {
        Component title = this.tr("exception.title", player == null ? this.tr("all_players") : Component.text(player));
        Component panel = this.tr("header", title, Component.text(page.index() + 1), Component.text(page.count()), Component.text(page.total()));
        int size = page.content().size();
        for (int i = 0; i < size; i++) {
            panel = panel.append(Component.newline()).append(this.exceptionRow(sender, page.content().get(i)));
        }
        if (size == 0) {
            panel = panel.append(Component.newline()).append(this.tr("empty"));
        }
        panel = panel.append(Component.newline()).append(this.navigation(sender, player, page.index(), page.count()));
        this.feedback(sender, Component.translatable().key("command.panel.message"), panel);
    }

    /**
     * 构建异常快照记录, 展示异常快照头文件状态、异常快照数据是否存在及可用操作.
     *
     * @param sender 接收记录的玩家或控制台
     * @param entry 本服异常快照索引记录
     * @return 包含标识、元数据、状态和操作的记录行
     */
    @NotNull
    private Component exceptionRow(@NotNull CommandSender sender, @NotNull SnapshotFiles.ExceptionEntry entry) {
        SnapshotMeta meta = entry.informationAvailable() ? entry.header().meta() : null;
        Component time = meta == null ? this.tr("unknown_time") : Component.text((sender instanceof Player ? SHORT_TIME : FULL_TIME).format(Instant.ofEpochMilli(meta.timestamp())));
        Component player = this.tr("unknown_player");
        Component source = this.tr("unknown_server");
        // 可读的异常快照头文件提供玩家身份与来源服, 缺失的信息仍以占位文本展示.
        if (meta != null) {
            String name = entry.header().playerName() == null ? meta.player().toString() : entry.header().playerName();
            player = Component.text(name + " (" + meta.player() + ")");
            source = Component.text(meta.server());
            if (sender instanceof Player) {
                player = Component.text(name).hoverEvent(Component.text(meta.player().toString())).clickEvent(ClickEvent.copyToClipboard(meta.player().toString()));
                String server = meta.server();
                String shortName = server.codePointCount(0, server.length()) <= SERVER_NAME_LENGTH
                        ? server : server.substring(0, server.offsetByCodePoints(0, SERVER_NAME_LENGTH - 3)) + "...";
                source = Component.text(shortName).hoverEvent(Component.text(server)).clickEvent(ClickEvent.copyToClipboard(server));
            }
        }
        // 列表只读取异常快照头文件, 异常快照数据存在时标记为待检查, 具体读取结果由查看命令提供.
        Component status = this.tr("exception.head_" + entry.headStatus().name().toLowerCase(Locale.ROOT));
        if (!entry.informationAvailable() && entry.headStatus() == SnapshotFiles.HeadStatus.AVAILABLE) {
            status = this.tr("exception.information_missing");
        }
        status = status.append(Component.space()).append(this.tr(entry.bodyPresent() ? "exception.body_unchecked" : "exception.body_missing"));
        // 玩家点击标识可复制完整相对路径, 所有查看与删除入口也使用该路径.
        String label = sender instanceof Player ? (meta == null ? entry.path().substring(entry.path().lastIndexOf('/') + 1) : meta.id().toString().substring(0, 8)) : entry.path();
        Component path = Component.text(label);
        if (sender instanceof Player) {
            Component hover = Component.text(entry.path());
            if (meta != null) {
                hover = hover.append(Component.newline()).append(this.tr("snapshot.hover", Component.text(meta.id().toString()), Component.text(meta.player().toString()),
                        Component.text(FULL_TIME.format(Instant.ofEpochMilli(meta.timestamp()))), Component.text(meta.cause().name()), Component.text(meta.server()),
                        this.tr(meta.pinned() ? "pinned_text" : "unpinned"), Component.text(meta.mcDataVersion())));
            }
            path = path.hoverEvent(hover).clickEvent(ClickEvent.copyToClipboard(entry.path()));
        }
        Component actions = this.action(sender, "view", "exception_view", entry.path(), false, true)
                .append(Component.space()).append(this.action(sender, "delete", "exception_delete", entry.path(), true, true));
        return this.tr("exception.row", path, time, player, Component.text(entry.category()),
                source, status, actions);
    }
}
