package net.momirealms.sparrow.sync.proxy.paper.configuration;

import io.papermc.paper.configuration.GlobalConfiguration;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.momirealms.sparrow.reflection.proxy.ASMProxyFactory;
import net.momirealms.sparrow.reflection.proxy.annotation.FieldGetter;
import net.momirealms.sparrow.reflection.proxy.annotation.ReflectionProxy;
import org.jetbrains.annotations.NotNull;

@ReflectionProxy(clazz = GlobalConfiguration.class, activeIf = "has_patch=paper && min_version=26.4")
public interface GlobalConfigurationProxy {
    GlobalConfigurationProxy INSTANCE = ASMProxyFactory.create(GlobalConfigurationProxy.class);

    @FieldGetter(name = "stats")
    @NotNull
    Object getStats(@NotNull Object target);

    @NotNull
    static Object2IntMap<Holder<Identifier>> forcedCustomStatValues() {
        return Stats.INSTANCE.getForcedCustomStatValues(INSTANCE.getStats(GlobalConfiguration.get()));
    }

    @ReflectionProxy(name = "io.papermc.paper.configuration.GlobalConfiguration$Stats", activeIf = "has_patch=paper && min_version=26.4")
    interface Stats {
        Stats INSTANCE = ASMProxyFactory.create(Stats.class);

        @FieldGetter(name = "forcedCustomStatValues")
        @NotNull
        Object2IntMap<Holder<Identifier>> getForcedCustomStatValues(@NotNull Object target);
    }
}
