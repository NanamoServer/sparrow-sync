package net.momirealms.sparrow.sync.proxy.minecraft.server;

import net.momirealms.sparrow.reflection.proxy.ASMProxyFactory;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldGetter;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldSetter;
import net.momirealms.sparrow.reflection.proxy.annotation.MethodInvoker;
import net.momirealms.sparrow.reflection.proxy.annotation.ReflectionProxy;
import net.momirealms.sparrow.reflection.proxy.annotation.Type;

import java.util.Map;
import java.util.Set;

@ReflectionProxy(name = "net.minecraft.server.PlayerAdvancements")
public interface PlayerAdvancementsProxy {
    PlayerAdvancementsProxy INSTANCE = ASMProxyFactory.create(PlayerAdvancementsProxy.class);

    @FieldGetter(name = "progress")
    Map<Object, Object> getProgress(Object target);

    @FieldGetter(name = "progressChanged")
    Set<Object> getProgressChanged(Object target);

    @FieldSetter(name = "progressChanged")
    void setProgressChanged(Object target, Set<Object> value);

    @FieldGetter(name = "criterionData", activeIf = "max_version=26.1.2")
    Map<Object, Set<Object>> getCriterionData(Object target);

    @FieldGetter(name = "activeTriggers", activeIf = "min_version=26.2")
    Map<Object, Map<Object, Object>> getActiveTriggers(Object target);

    @MethodInvoker(name = "markForVisibilityUpdate")
    void markForVisibilityUpdate(Object target, @Type(name = "net.minecraft.advancements.AdvancementHolder") Object advancement);

    @MethodInvoker(name = "flushDirty")
    void flushDirty(Object target, @Type(name = "net.minecraft.server.level.ServerPlayer") Object player, boolean showAdvancements);
}
