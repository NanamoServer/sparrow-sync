package net.momirealms.sparrow.sync.plugin.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.renderer.TranslatableComponentRenderer;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.feature.DumpAllCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.ExceptionDeleteCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.ExceptionListCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.ExceptionViewCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.GuiCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.ImportAllCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.InventorySeeCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.MigrateCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.ReloadCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotCaptureCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotDeleteCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotExportCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotImportCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotListCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotPinCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotRestoreCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotUnpinCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.SnapshotViewCommand;
import net.momirealms.sparrow.sync.plugin.command.feature.StatusCommand;
import net.momirealms.sparrow.sync.plugin.configuration.CommandsConfig;
import net.momirealms.sparrow.sync.util.PlayerUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

public final class CommandManager {
    private final SparrowSync plugin;
    private final CommandsConfig.ConfigDefinition config;
    private final TranslatableComponentRenderer<Locale> feedbackRenderer = new TranslatableComponentRenderer<>() {
        @NotNull
        @Override
        protected Component renderTranslatable(@NotNull TranslatableComponent component, @Nullable Locale locale) {
            Component rendered = CommandManager.this.plugin.translationManager().render(component, locale).mergeStyle(component);
            return this.render(rendered, locale);
        }
    };

    public CommandManager(@NotNull SparrowSync plugin) {
        this.plugin = plugin;
        this.config = plugin.configurationManager().commandsConfig().configDefinition();
    }


    // ===== 命令注册 =====
    // 启动时按 commands.yml 装配所有入口, Paper 重建命令树时重新提交同一组根节点.

    public void registerDefaultFeatures() {
        this.register(
                new ReloadCommand(this.plugin),
                new StatusCommand(this.plugin),
                new InventorySeeCommand(this.plugin, false),
                new InventorySeeCommand(this.plugin, true),
                new GuiCommand(this.plugin),
                new SnapshotListCommand(this.plugin),
                new SnapshotViewCommand(this.plugin),
                new SnapshotCaptureCommand(this.plugin),
                new SnapshotRestoreCommand(this.plugin),
                new SnapshotPinCommand(this.plugin),
                new SnapshotUnpinCommand(this.plugin),
                new SnapshotDeleteCommand(this.plugin),
                new SnapshotExportCommand(this.plugin),
                new SnapshotImportCommand(this.plugin),
                new ExceptionListCommand(this.plugin),
                new ExceptionViewCommand(this.plugin),
                new ExceptionDeleteCommand(this.plugin),
                new DumpAllCommand(this.plugin),
                new ImportAllCommand(this.plugin),
                new MigrateCommand(this.plugin)
        );
    }

    @NotNull
    public CommandConfig getConfig(@NotNull String id) {
        return this.config.command(id);
    }

    /**
     * 一次提交所有功能, 共享同一根命令的入口会合并.
     *
     * @throws IllegalArgumentException 两个功能占用同一执行位置或同名参数的解析规则冲突
     */
    public void register(@NotNull CommandFeature @NotNull ... features) {
        Map<String, List<Branch>> roots = new LinkedHashMap<>();
        for (CommandFeature feature : features) {
            CommandConfig config = this.getConfig(feature.id());
            if (!config.isEnable()) continue;
            config.normalizeUsages();
            List<String> usages = config.getUsages();
            for (int i = 0, size = usages.size(); i < size; i++) {
                String[] path = usages.get(i).substring(1).split(" ");
                addPath(roots, path, feature, config);
            }
        }

        // 启用时先检查整棵命令树, 让冲突在安装注册回调前暴露.
        List<LiteralCommandNode<CommandSourceStack>> commands = new ArrayList<>(roots.size());
        for (Map.Entry<String, List<Branch>> root : roots.entrySet()) {
            commands.add((LiteralCommandNode<CommandSourceStack>) merge("/" + root.getKey(), root.getValue()));
        }
        this.plugin.javaPlugin().getLifecycleManager().registerEventHandler(
                LifecycleEvents.COMMANDS,
                event -> {
                    Commands registrar = event.registrar();
                    commands.forEach(registrar::register);
                }
        );
    }


    // ===== 路径与权限合并 =====
    // 每条 usage 先独立构建. 递归合并时向下传递执行条件, 再向上汇总可见性.

    private static void addPath(@NotNull Map<String, List<Branch>> roots, @NotNull String[] path, @NotNull CommandFeature feature, @NotNull CommandConfig config) {
        LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(path[path.length - 1]);
        feature.build(builder);
        for (int i = path.length - 2; i >= 0; i--) {
            builder = Commands.literal(path[i]).then(builder);
        }
        Predicate<CommandSourceStack> allowed = source -> config.canUse(source.getSender());
        roots.computeIfAbsent(path[0], key -> new ArrayList<>())
                .add(new Branch(feature.id(), builder.build(), allowed));
    }

    // 同级同名节点共用一个构建器. 每条完整命令只能有一个执行者.
    @NotNull
    private static CommandNode<CommandSourceStack> merge(@NotNull String path, @NotNull List<Branch> branches) {
        Branch first = branches.getFirst();
        ArgumentBuilder<CommandSourceStack, ?> builder = first.node().createBuilder();
        Map<String, List<Branch>> children = new LinkedHashMap<>();
        Branch executor = null;
        for (int i = 0, size = branches.size(); i < size; i++) {
            Branch branch = branches.get(i);
            if (i > 0 && !first.compatibleWith(branch)) throw conflict(path, first, branch);
            if (branch.node().getCommand() != null) {
                if (executor != null) throw conflict(path, executor, branch);
                executor = branch;
            }
            for (CommandNode<CommandSourceStack> child : branch.node().getChildren()) {
                Branch next = new Branch(branch.id(), child, branch.allowed());
                children.computeIfAbsent(child.getName(), key -> new ArrayList<>())
                        .add(next);
            }
        }

        // 共享父节点只要有一个可用分支就可见, 每条分支仍继承自己的权限和发送者限制.
        Predicate<CommandSourceStack> visible = executor == null ? source -> false : executor.allowed();
        for (List<Branch> group : children.values()) {
            CommandNode<CommandSourceStack> child = merge(path + " " + group.getFirst().node().getUsageText(), group);
            builder.then(child);
            visible = visible.or(child.getRequirement());
        }
        if (executor != null && branches.size() > 1) {
            builder.executes(executor::run);
        }
        return builder.requires(visible).build();
    }

    @NotNull
    private static IllegalArgumentException conflict(@NotNull String path, @NotNull Branch first, @NotNull Branch second) {
        return new IllegalArgumentException("Command path conflict in commands.yml: " + path + " (" + first.id() + ", " + second.id() + ")");
    }


    // ===== 命令反馈 =====
    // 玩家使用客户端语言, 控制台沿用配置中的默认语言.

    @NotNull
    Component renderFeedback(@NotNull CommandSender sender, @NotNull TranslatableComponent component) {
        Locale locale = sender instanceof Player player ? PlayerUtils.locale(player) : null;
        return this.feedbackRenderer.render(component, locale);
    }

    // 同一节点在不同命令路径上可能有不同的权限. 合并前保留各自的来源和完整条件.
    private record Branch(@NotNull String id, @NotNull CommandNode<CommandSourceStack> node, @NotNull Predicate<CommandSourceStack> allowed) {
        private Branch {
            allowed = allowed.and(node.getRequirement());
        }

        private boolean compatibleWith(@NotNull Branch other) {
            if (this.node instanceof LiteralCommandNode<?>) return other.node instanceof LiteralCommandNode<?>;
            if (!(this.node instanceof ArgumentCommandNode<?, ?> left) || !(other.node instanceof ArgumentCommandNode<?, ?> right)) return false;
            // 同名节点只能保留一个解析器和补全器. 字符串参数按读取模式区分, 例如单词和整行文本.
            if (left.getCustomSuggestions() != right.getCustomSuggestions()) return false;
            if (left.getType() instanceof StringArgumentType leftString && right.getType() instanceof StringArgumentType rightString) {
                return leftString.getType() == rightString.getType();
            }
            return left.getType().equals(right.getType());
        }

        // 此节点也可能是另一条命令的前缀, 能访问下级命令不代表能执行本级命令.
        private int run(@NotNull CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            if (!this.allowed.test(context.getSource())) throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create();
            return this.node.getCommand().run(context);
        }
    }
}
