package net.momirealms.sparrow.sync.plugin.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.CustomArgumentType;
import io.papermc.paper.command.brigadier.argument.resolvers.PlayerProfileListResolver;
import org.jetbrains.annotations.NotNull;

// 客户端用原版档案参数识别中文名, 服务端保留原文供本服或跨服查询.
interface PlayerNameArgument extends CustomArgumentType<String, PlayerProfileListResolver> {

    @NotNull
    @Override
    default ArgumentType<PlayerProfileListResolver> getNativeType() {
        return ArgumentTypes.playerProfiles();
    }

    @NotNull
    @Override
    default String parse(@NotNull StringReader reader) throws CommandSyntaxException {
        if (!reader.canRead() || reader.peek() == '@' || reader.peek() == ' ') {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
        }
        // 名字只读到第一个空格, 页码和快照 UUID 由后续节点解析.
        int start = reader.getCursor();
        while (reader.canRead() && reader.peek() != ' ') {
            reader.skip();
        }
        return reader.getString().substring(start, reader.getCursor());
    }
}