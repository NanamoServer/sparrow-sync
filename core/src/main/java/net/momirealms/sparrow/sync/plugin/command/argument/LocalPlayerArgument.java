package net.momirealms.sparrow.sync.plugin.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public enum LocalPlayerArgument implements PlayerNameArgument {
    INSTANCE;

    // 查看背包的命令仅限玩家使用. 可见性表要在查看者所属线程读取.
    @NotNull
    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(@NotNull CommandContext<S> context, @NotNull SuggestionsBuilder builder) {
        CommandSourceStack source = (CommandSourceStack) context.getSource();
        if (!(source.getSender() instanceof Player viewer)) return Suggestions.empty();
        CompletableFuture<Suggestions> result = new CompletableFuture<>();
        return result.completeAsync(
                () -> this.suggest(viewer, builder),
                task -> SparrowSync.instance().scheduler().platform().run(task, () -> result.complete(builder.build()), viewer)
        );
    }

    @NotNull
    private Suggestions suggest(@NotNull Player viewer, @NotNull SuggestionsBuilder builder) {
        String prefix = builder.getRemaining();
        for (Player player : Bukkit.getOnlinePlayers()) {
            String name = player.getName();
            if (name.regionMatches(true, 0, prefix, 0, prefix.length()) && viewer.canSee(player)) {
                builder.suggest(name);
            }
        }
        return builder.build();
    }
}