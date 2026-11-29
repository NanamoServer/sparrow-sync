package net.momirealms.sparrow.sync.redis.heartbeats;

import io.netty.buffer.ByteBuf;
import net.momirealms.sparrow.message.MessageIdentifier;
import net.momirealms.sparrow.message.codec.MessageCodec;
import net.momirealms.sparrow.message.message.TwoWayResponseMessage;
import net.momirealms.sparrow.message.util.ByteBufHelper;
import org.jetbrains.annotations.NotNull;

public final class ServerProbeResponseMessage extends TwoWayResponseMessage {
    public static final MessageIdentifier ID = MessageIdentifier.of("sparrow_sync", "server_probe_response");
    public static final MessageCodec<ServerProbeResponseMessage> CODEC = MessageCodec.of(ServerProbeResponseMessage::write, ServerProbeResponseMessage::new);

    private final String token;

    ServerProbeResponseMessage(@NotNull String token) {
        this.token = token;
    }

    private ServerProbeResponseMessage(ByteBuf buf) {
        this.token = ByteBufHelper.readUtf8(buf, 128);
    }

    private void write(ByteBuf buf) {
        ByteBufHelper.writeUtf8(buf, this.token, 128);
    }

    @NotNull
    public String token() {
        return this.token;
    }

    @Override
    @NotNull
    public MessageIdentifier identifier() {
        return ID;
    }
}
