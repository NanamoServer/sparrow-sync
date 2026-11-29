package net.momirealms.sparrow.sync.proxy.minecraft.server.network;

import net.momirealms.sparrow.reflection.proxy.ASMProxyFactory;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldSetter;
import net.momirealms.sparrow.reflection.proxy.annotation.MethodInvoker;
import net.momirealms.sparrow.reflection.proxy.annotation.ReflectionProxy;
import net.momirealms.sparrow.reflection.proxy.annotation.Type;
import net.momirealms.sparrow.sync.proxy.minecraft.network.protocol.PacketProxy;

@ReflectionProxy(name = "net.minecraft.server.network.ServerCommonPacketListenerImpl")
public interface ServerCommonPacketListenerImplProxy {
    ServerCommonPacketListenerImplProxy INSTANCE = ASMProxyFactory.create(ServerCommonPacketListenerImplProxy.class);

    @MethodInvoker(name = "send")
    void send(Object target, @Type(clazz = PacketProxy.class) Object packet);

    @FieldSetter(name = "closed")
    void setClosed(Object target, boolean closed);

    @FieldSetter(name = "closedListenerTime")
    void setClosedListenerTime(Object target, long closedListenerTime);
}
