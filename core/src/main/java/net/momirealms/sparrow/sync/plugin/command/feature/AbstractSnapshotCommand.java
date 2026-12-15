package net.momirealms.sparrow.sync.plugin.command.feature;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.player.PlayerIdentity;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandConfig;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

abstract class AbstractSnapshotCommand extends CommandFeature {
    protected AbstractSnapshotCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    // ===== 身份查询与操作结果 =====
    // 解析历史玩家和处理快照操作都可能跨线程, 回调只持有发送者和业务参数.

    protected void withPlayer(@NotNull CommandSender sender, @NotNull String name, @NotNull Consumer<PlayerIdentity> action) {
        this.plugin.playerDirectory().resolve(name).whenComplete((player, failure) -> {
            if (failure != null) {
                this.feedback(sender, MessageConstants.COMMAND_QUERY_FAILED);
            } else if (player.isEmpty()) {
                this.feedback(sender, MessageConstants.COMMAND_PLAYER_NOT_FOUND, Component.text(name));
            } else {
                action.accept(player.get());
            }
        });
    }

    protected <T> void finish(@NotNull CommandSender sender, @NotNull CompletableFuture<T> operation, @NotNull Consumer<T> feedback) {
        operation.whenComplete((result, failure) -> {
            if (failure != null) {
                this.plugin.logger().warn(TranslationManager.console("log.command.snapshot_failed", this.id()), failure);
                this.feedback(sender, MessageConstants.COMMAND_QUERY_FAILED);
                return;
            }
            feedback.accept(result);
        });
    }

    // 短 ID 用于显示, 悬停和复制使用完整 UUID.
    protected void snapshotFeedback(@NotNull CommandSender sender, @NotNull String key, @NotNull String player, @Nullable UUID snapshotId, @NotNull String detail) {
        Component id = snapshotId == null ? Component.empty() : Component.text(snapshotId.toString().substring(0, 8))
                .hoverEvent(Component.text(snapshotId.toString()))
                .clickEvent(ClickEvent.copyToClipboard(snapshotId.toString()));
        this.feedback(sender, Component.translatable().key("command.snapshot." + key), Component.text(player), id, Component.text(detail));
    }


    // ===== 聊天面板 =====
    // 快照列表和异常详情共用命令入口. 每次渲染都按发送者当前权限生成操作链接.

    // 查询可能把越界页码夹回末页, 翻页链接以实际返回的页码为准.
    @NotNull
    protected Component navigation(@NotNull CommandSender sender, @Nullable String player, int index, int count) {
        String prefix = player == null ? "" : player + " ";
        return this.tr(
                "navigation",
                this.action(sender, "previous", this.id(), prefix + index, false, index > 0),
                Component.text(index + 1),
                Component.text(count),
                this.action(sender, "next", this.id(), prefix + (index + 2), false, index < count - 1),
                this.action(sender, "refresh", this.id(), prefix + (index + 1), false, true)
        );
    }

    /**
     * 根据命令当前配置和发送者权限构建操作文本.
     *
     * @param sender 操作文本的接收者
     * @param label 操作名称, 用于选择翻译模板
     * @param featureId 操作对应的已注册命令功能标识
     * @param arguments 附加在命令入口后的完整参数
     * @param suggest 是否仅填入聊天输入框, 等待玩家确认发送
     * @param available 当前记录或页码是否允许执行此操作
     * @return 可点击的玩家操作或包含完整命令的控制台文本, 不可用时显示禁用状态
     */
    @NotNull
    protected Component action(@NotNull CommandSender sender, @NotNull String label, @NotNull String featureId, @NotNull String arguments, boolean suggest, boolean available) {
        CommandConfig config = this.plugin.commandManager().getConfig(featureId);
        Component caption = this.tr("label." + label);
        String usage = config.firstUsage();
        boolean permitted = config.canUse(sender);
        if (!available || usage == null || !permitted) {
            Component reason = this.tr(!permitted ? "no_permission" : switch (label) {
                case "previous" -> !available ? "first_page" : "unavailable";
                case "next" -> !available ? "last_page" : "unavailable";
                case "view" -> "gui_pending";
                default -> "unavailable";
            });
            return sender instanceof Player ? this.tr("disabled", caption).hoverEvent(reason) : this.tr("console.disabled", caption, reason);
        }
        String command = usage + " " + arguments;
        if (!(sender instanceof Player)) {
            return this.tr("console.action", caption, Component.text(command));
        }
        // 删除链接只填入聊天输入框, 玩家确认发送后才执行删除.
        Component hover = switch (label) {
            case "pin", "unpin" -> this.tr("hint." + label, Component.text(command));
            default -> suggest ? this.tr("confirm", Component.text(command)) : Component.text(command);
        };
        return this.tr("action." + label, caption)
                .hoverEvent(hover)
                .clickEvent(suggest ? ClickEvent.suggestCommand(command) : ClickEvent.runCommand(command));
    }

    @NotNull
    protected Component tr(@NotNull String key, @NotNull Component... arguments) {
        // 翻译节点只承载模板参数, 后续行与按钮挂在外层, 随模板替换后仍保留.
        return Component.empty().append(Component.translatable("command.panel." + key).arguments(arguments));
    }
}
