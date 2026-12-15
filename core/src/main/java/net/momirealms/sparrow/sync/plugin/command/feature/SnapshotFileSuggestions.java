package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import net.momirealms.sparrow.sync.snapshot.exception.ExceptionHeader;
import net.momirealms.sparrow.sync.snapshot.local.SnapshotFiles;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

enum SnapshotFileSuggestions implements SuggestionProvider<CommandSourceStack> {
    OUTPUT, EXCEPTION, DUMP;

    @NotNull
    @Override
    public CompletableFuture<Suggestions> getSuggestions(@NotNull CommandContext<CommandSourceStack> context, @NotNull SuggestionsBuilder builder) {
        SparrowSync plugin = SparrowSync.instance();
        return CompletableFuture.supplyAsync(() -> this.scan(plugin.snapshotService().files(), builder), plugin.scheduler().async());
    }

    // 整库导入只接受 dump 目录下的 ZIP, 其余命令使用相对于各自目录的完整路径.
    @NotNull
    private Suggestions scan(@NotNull SnapshotFiles files, @NotNull SuggestionsBuilder builder) {
        Path directory = switch (this) {
            case OUTPUT -> files.output();
            case EXCEPTION -> files.exceptions();
            case DUMP -> files.dump();
        };
        try (Stream<Path> paths = Files.walk(directory, this == DUMP ? 1 : Integer.MAX_VALUE)) {
            paths.filter(Files::isRegularFile)
                    .map(path -> directory.relativize(path).toString().replace('\\', '/'))
                    .forEach(name -> this.suggest(builder, name));
        } catch (IOException | UncheckedIOException ignored) {
            // 补全期间文件可能已被移走, 保留已经找到的候选项.
        }
        return builder.build();
    }

    private void suggest(@NotNull SuggestionsBuilder builder, @NotNull String name) {
        // 异常快照可能只剩头文件. 头文件和正文指向同一个操作入口, Brigadier 会合并重复建议.
        if (this == EXCEPTION && name.endsWith(ExceptionHeader.SUFFIX)) {
            name = name.substring(0, name.length() - ExceptionHeader.SUFFIX.length());
        }
        String prefix = builder.getRemaining();
        if (!name.regionMatches(true, 0, prefix, 0, prefix.length())) return;
        if (this == DUMP ? name.toLowerCase(Locale.ROOT).endsWith(".zip") : SnapshotFiles.supported(Path.of(name))) {
            builder.suggest(name);
        }
    }
}