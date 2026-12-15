package net.momirealms.sparrow.sync.plugin.command;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class CommandConfig {
    private boolean enable;
    private @Nullable String permission;
    private List<String> usages = new ArrayList<>();

    private CommandConfig() {}

    /**
     * 创建一个完整的命令配置实例.
     *
     * @param enable 是否启用该命令功能
     * @param usages 命令用法列表, 每项通常为以 / 开头的完整命令路径
     * @param permission 执行命令所需权限节点, 允许为 null
     */
    public CommandConfig(boolean enable, @NotNull List<String> usages, @Nullable String permission) {
        this.enable = enable;
        this.usages = usages;
        this.permission = permission;
    }

    public boolean isEnable() {
        return this.enable;
    }

    /**
     * 返回命令用法列表, 例如 "/template reload".
     */
    @NotNull
    public List<String> getUsages() {
        return this.usages;
    }

    @Nullable
    public String getPermission() {
        return this.permission;
    }

    public boolean canUse(@NotNull CommandSender sender) {
        return this.permission == null || this.permission.isEmpty() || sender.hasPermission(this.permission);
    }

    // 注册和聊天链接共用规范化后的路径, 管理员配置的入口顺序决定首选命令.
    void normalizeUsages() {
        this.usages = this.usages.stream()
                .filter(usage -> usage.startsWith("/"))
                .map(usage -> usage.substring(1).trim())
                .filter(path -> !path.isEmpty())
                .map(path -> "/" + path.replaceAll("\\s+", " "))
                .toList();
    }

    @Nullable
    public String firstUsage() {
        return this.enable && !this.usages.isEmpty() ? this.usages.getFirst() : null;
    }
}
