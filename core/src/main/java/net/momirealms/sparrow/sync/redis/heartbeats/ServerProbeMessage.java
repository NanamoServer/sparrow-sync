package net.momirealms.sparrow.sync.redis.heartbeats;

import io.netty.buffer.ByteBuf;
import net.momirealms.sparrow.message.MessageIdentifier;
import net.momirealms.sparrow.message.codec.MessageCodec;
import net.momirealms.sparrow.message.message.TwoWayRequestMessage;
import net.momirealms.sparrow.message.util.ByteBufHelper;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class ServerProbeMessage extends TwoWayRequestMessage<ServerProbeResponseMessage> {
    public static final MessageIdentifier ID = MessageIdentifier.of("sparrow_sync", "server_probe");
    public static final MessageCodec<ServerProbeMessage> CODEC = MessageCodec.of(ServerProbeMessage::write, ServerProbeMessage::new);
    private static volatile ServerHeartBeats registry;

    private final String token;

    ServerProbeMessage(@NotNull String token) {
        this.token = token;
    }

    private ServerProbeMessage(ByteBuf buf) {
        this.token = ByteBufHelper.readUtf8(buf, 128);
    }

    private void write(ByteBuf buf) {
        ByteBufHelper.writeUtf8(buf, this.token, 128);
    }

    @Override
    @NotNull
    public MessageIdentifier identifier() {
        return ID;
    }

    @Override
    @NotNull
    public CompletableFuture<ServerProbeResponseMessage> handleRequest() {
        // 本服的身份注册表尚未装配时不应答: 此刻还没占用任何身份, 沉默即"这个 id 无人存活".
        ServerHeartBeats registry = ServerProbeMessage.registry;
        return CompletableFuture.completedFuture(registry == null ? null : registry.answerProbe(this.token));
    }

    // 同名的另一个进程也必须收到这次探测.
    @Override
    public boolean shortCircuitLocally() {
        return false;
    }

    static void registry(@NotNull ServerHeartBeats registry) {
        ServerProbeMessage.registry = registry;
    }
}
