package net.momirealms.sparrow.sync.plugin.command.feature;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.momirealms.sparrow.sync.plugin.SparrowSync;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class DumpAllCommand extends AbstractDumpCommand {
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss-SSS").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS XXX").withZone(ZoneId.systemDefault());

    public DumpAllCommand(@NotNull SparrowSync plugin) {
        super(plugin);
    }

    @NotNull
    @Override
    public String id() {
        return "dump_all";
    }

    @Override
    public void build(@NotNull LiteralArgumentBuilder<CommandSourceStack> builder) {
        builder.executes(context -> this.dump(context.getSource().getSender(), null));
        builder.then(Commands.argument("file", StringArgumentType.greedyString())
                .executes(context -> this.dump(context.getSource().getSender(), StringArgumentType.getString(context, "file"))));
    }

    private int dump(@NotNull CommandSender sender, @Nullable String file) {
        Instant start = Instant.now();
        String name = file == null ? "sparrow-sync-dump-" + FILE_TIME.format(start) + ".zip" : file;
        String target = name.toLowerCase(Locale.ROOT).endsWith(".zip") ? name : name + ".zip";
        this.feedback(sender, Component.translatable().key("command.dump_all.started"), Component.text(DISPLAY_TIME.format(start)));
        this.run(sender, dump -> dump.dump(target, start.toEpochMilli()));
        return Command.SINGLE_SUCCESS;
    }
}
