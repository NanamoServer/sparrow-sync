package net.momirealms.sparrow.sync.plugin.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public enum NetworkPlayerArgument implements PlayerNameArgument {
    INSTANCE;

    // 只补全全服在线名字, 执行命令时仍可查询历史玩家.
    @NotNull
    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(@NotNull CommandContext<S> context, @NotNull SuggestionsBuilder builder) {
        SparrowSync.instance().playerDirectory().suggestNames(builder.getRemaining(), builder::suggest);
        return builder.buildFuture();
    }
}