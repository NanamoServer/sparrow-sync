package net.momirealms.sparrow.sync.plugin.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.util.PlayerUtils;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public abstract class CommandFeature {
    protected final SparrowSync plugin;

    protected CommandFeature(@NotNull SparrowSync plugin) {
        this.plugin = plugin;
    }

    // 对应 commands.yml 中的功能标识, 同一功能的所有入口共用这份配置.
    @NotNull
    public abstract String id();

    // 传入配置路径的末级节点, 每条入口分别挂接参数和执行逻辑.
    public abstract void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder);

    protected void feedback(@NotNull CommandSender sender, @NotNull TranslatableComponent.Builder key, @NotNull Component @NotNull ... args) {
        // 从共享的翻译键创建独立消息, 避免多次发送时复用上一次的参数.
        TranslatableComponent component = ((TranslatableComponent) key.asComponent()).arguments(args);
        PlayerUtils.sendMessage(sender, this.plugin.commandManager().renderFeedback(sender, component));
    }
}
