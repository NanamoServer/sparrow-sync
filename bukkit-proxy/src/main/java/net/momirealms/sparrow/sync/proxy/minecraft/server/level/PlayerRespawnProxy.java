package net.momirealms.sparrow.sync.proxy.minecraft.server.level;

import net.momirealms.sparrow.reflection.proxy.ASMProxyFactory;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldGetter;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldSetter;
import net.momirealms.sparrow.reflection.proxy.annotation.ReflectionProxy;

@ReflectionProxy(name = "net.minecraft.server.level.ServerPlayer")
public interface PlayerRespawnProxy {
    PlayerRespawnProxy INSTANCE = ASMProxyFactory.create(PlayerRespawnProxy.class);

    @FieldGetter(name = "respawnConfig")
    Object getConfig(Object target);

    @FieldSetter(name = "respawnConfig")
    void setConfig(Object target, Object value);
}
