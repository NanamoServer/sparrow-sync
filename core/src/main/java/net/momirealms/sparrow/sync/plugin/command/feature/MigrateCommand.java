package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.compatibility.migration.MigrationSource;
import net.momirealms.sparrow.sync.compatibility.migration.SnapshotMigration;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandConfig;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import net.momirealms.sparrow.sync.plugin.configuration.ServerConfig;
import net.momirealms.sparrow.sync.snapshot.SnapshotDump;
import net.momirealms.sparrow.sync.snapshot.local.SnapshotFiles;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class MigrateCommand extends CommandFeature {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss-SSS").withZone(ZoneId.systemDefault());

    public MigrateCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "migrate";
    }

    // ===== 发起迁移 =====
    // 控制台选择数据来源, 生成的 ZIP 同时用于本次导入和失败后的手动重试.

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.then(Commands.argument("source", StringArgumentType.word())
                .suggests((context, suggestions) -> {
                    String prefix = suggestions.getRemainingLowerCase();
                    if ("husksync".startsWith(prefix)) suggestions.suggest("husksync");
                    if ("invsync".startsWith(prefix)) suggestions.suggest("invsync");
                    return suggestions.buildFuture();
                })
                .executes(context -> this.run(context.getSource().getSender(), StringArgumentType.getString(context, "source").toLowerCase(Locale.ROOT))));
    }

    private int run(@NotNull CommandSender sender, @NotNull String name) {
        if (!(sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender)) {
            this.feedback(sender, Component.translatable().key("command.migrate.console_only"));
            return 0;
        }
        MigrationSource source = switch (name) {
            case "husksync" -> this.plugin.compatibilityManager().huskSyncMigration();
            case "invsync" -> this.plugin.compatibilityManager().invSyncMigration();
            default -> null;
        };
        if (source == null) {
            this.feedback(sender, Component.translatable().key("command.migrate.unavailable"), Component.text(name));
            return 0;
        }
        long started = System.currentTimeMillis();
        String file = "sparrow-sync-migrate-" + name + "-" + FILE_TIME.format(Instant.ofEpochMilli(started)) + ".zip";
        SnapshotFiles files = this.plugin.snapshotService().files();
        SnapshotDump importer = new SnapshotDump(this.plugin.storageProvider(), files, this.plugin.binaryCodec(), this.plugin.mapSyncService()::importedMap, this.plugin.snapshotCache());
        SnapshotMigration migration = new SnapshotMigration(files, this.plugin.binaryCodec(), importer, ServerConfig.serverId());
        CompletableFuture.supplyAsync(() -> migration.migrate(file, source, started, progress -> this.progress(sender, name, progress)), this.plugin.scheduler().async())
                .whenComplete((result, failure) -> {
                    if (failure != null) {
                        this.plugin.logger().warn("Migration failed: " + name, failure);
                        this.feedback(sender, Component.translatable().key("command.query_failed"));
                        return;
                    }
                    this.completed(sender, result);
                });
        return Command.SINGLE_SUCCESS;
    }


    // ===== 进度与结果 =====
    // 输出区分生成和导入阶段, 只有 ZIP 已经生成时才提供导入重试命令.

    private void progress(@NotNull CommandSender sender, @NotNull String source, @NotNull SnapshotMigration.Result result) {
        SnapshotDump.Result imported = result.imported();
        String stage = imported == null ? "generating" : "importing";
        this.feedback(
                sender,
                Component.translatable().key("command.migrate." + stage),
                Component.text(source),
                Component.text(result.file().toString()),
                Component.text(result.converted() + result.failed()),
                Component.text(result.converted()),
                Component.text(result.failed()),
                Component.text(imported == null ? 0 : imported.snapshots()),
                Component.text(imported == null ? 0 : imported.failed())
        );
    }

    private void completed(@NotNull CommandSender sender, @NotNull SnapshotMigration.Result result) {
        SnapshotDump.Result imported = result.imported();
        Throwable failure = result.failure() != null ? result.failure() : imported.failure();
        String status;
        if (result.failure() != null) {
            status = "generation_failed";
        } else if (imported.failure() != null) {
            status = "import_failed";
        } else {
            status = result.failed() + imported.failed() == 0 ? "completed" : "partial";
        }
        this.feedback(
                sender,
                Component.translatable().key("command.migrate." + status),
                Component.text(result.file().toString()),
                Component.text(result.converted()),
                Component.text(result.failed()),
                Component.text(imported == null ? 0 : imported.snapshots()),
                Component.text(imported == null ? 0 : imported.failed()),
                Component.text(result.elapsedMillis()),
                Component.text(this.plugin.snapshotService().files().exceptions().toString()),
                Component.text(imported == null ? result.current() : imported.current()),
                Component.text(failure == null ? "" : failure.toString())
        );
        if (failure != null) {
            this.plugin.logger().warn("Migration failed at " + (imported == null ? result.current() : imported.current()), failure);
        }
        if (result.failure() == null && imported.failure() != null) {
            CommandConfig config = this.plugin.commandManager().getConfig("import_all");
            String usage = config.firstUsage();
            if (usage != null && config.canUse(sender)) {
                this.feedback(sender, Component.translatable().key("command.migrate.retry"), Component.text(usage + " " + result.file().getFileName()));
            }
        }
    }
}
