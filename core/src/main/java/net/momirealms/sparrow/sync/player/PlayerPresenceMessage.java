package net.momirealms.sparrow.sync.player;

import io.netty.buffer.ByteBuf;
import net.momirealms.sparrow.message.MessageIdentifier;
import net.momirealms.sparrow.message.message.OneWayMessage;
import net.momirealms.sparrow.message.codec.MessageCodec;
import net.momirealms.sparrow.message.util.ByteBufHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

public final class PlayerPresenceMessage extends OneWayMessage {
    public static final MessageIdentifier ID = MessageIdentifier.of("sparrow_sync", "player_presence");
    public static final MessageCodec<PlayerPresenceMessage> CODEC = MessageCodec.of(PlayerPresenceMessage::write, PlayerPresenceMessage::new);
    private static volatile @Nullable Consumer<PlayerPresenceMessage> listener;

    private final String serverId;
    private final UUID uuid;
    private final String name;
    private final boolean joined;

    public PlayerPresenceMessage(@NotNull String serverId, @NotNull UUID uuid, @NotNull String name, boolean joined) {
        this.serverId = serverId;
        this.uuid = uuid;
        this.name = name;
        this.joined = joined;
    }

    @NotNull
    public String serverId() {
        return this.serverId;
    }

    @NotNull
    public UUID uuid() {
        return this.uuid;
    }

    @NotNull
    public String name() {
        return this.name;
    }

    public boolean joined() {
        return this.joined;
    }

    private PlayerPresenceMessage(ByteBuf buffer) {
        this(ByteBufHelper.readUtf8(buffer, 32767), new UUID(buffer.readLong(), buffer.readLong()), ByteBufHelper.readUtf8(buffer, 64), buffer.readBoolean());
    }

    private void write(ByteBuf buffer) {
        ByteBufHelper.writeUtf8(buffer, this.serverId, 32767);
        buffer.writeLong(this.uuid.getMostSignificantBits());
        buffer.writeLong(this.uuid.getLeastSignificantBits());
        ByteBufHelper.writeUtf8(buffer, this.name, 64);
        buffer.writeBoolean(this.joined);
    }

    public static void listener(@Nullable Consumer<PlayerPresenceMessage> listener) {
        PlayerPresenceMessage.listener = listener;
    }

    @Override
    @NotNull
    public MessageIdentifier identifier() {
        return ID;
    }

    @Override
    public void handle() {
        Consumer<PlayerPresenceMessage> listener = PlayerPresenceMessage.listener;
        if (listener != null) {
            listener.accept(this);
        }
    }
}
