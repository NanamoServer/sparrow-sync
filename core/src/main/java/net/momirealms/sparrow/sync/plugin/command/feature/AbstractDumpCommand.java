package net.momirealms.sparrow.sync.plugin.command.feature;

import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.locale.MessageConstants;
import net.momirealms.sparrow.sync.locale.TranslationManager;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.plugin.command.CommandFeature;
import net.momirealms.sparrow.sync.snapshot.SnapshotDump;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

abstract class AbstractDumpCommand extends CommandFeature {
    protected AbstractDumpCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    protected void run(@NotNull CommandSender sender, @NotNull Function<SnapshotDump, SnapshotDump.Result> operation) {
        SnapshotDump dump = new SnapshotDump(
                this.plugin.storageProvider(),
                this.plugin.snapshotService().files(),
                this.plugin.binaryCodec(),
                this.plugin.mapSyncService()::importedMap,
                this.plugin.snapshotCache()
        );
        CompletableFuture.supplyAsync(() -> operation.apply(dump), this.plugin.scheduler().async())
                .whenComplete((result, failure) -> {
                    if (failure != null) {
                        this.plugin.logger().warn(TranslationManager.console("log.command.snapshot_failed", this.id()), failure);
                        this.feedback(sender, MessageConstants.COMMAND_QUERY_FAILED);
                        return;
                    }
                    String key = "command." + this.id() + (result.failure() == null ? ".completed" : ".failed");
                    this.feedback(
                            sender,
                            Component.translatable().key(key),
                            Component.text(result.file().toString()),
                            Component.text(result.users()),
                            Component.text(result.maps()),
                            Component.text(result.snapshots()),
                            Component.text(result.failed()),
                            Component.text(result.elapsedMillis()),
                            Component.text(this.plugin.snapshotService().files().exceptions().toString()),
                            Component.text(result.current())
                    );
                    if (result.failure() != null) {
                        this.plugin.logger().warn(TranslationManager.console("log.command.snapshot_failed", this.id()), result.failure());
                    }
                });
    }
}
