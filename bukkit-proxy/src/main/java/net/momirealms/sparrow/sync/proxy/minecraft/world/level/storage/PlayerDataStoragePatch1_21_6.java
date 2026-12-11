package net.momirealms.sparrow.sync.proxy.minecraft.world.level.storage;

import com.mojang.datafixers.DataFixer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerDataStoragePatch1_21_6 extends PlayerDataStoragePatch {

    public PlayerDataStoragePatch1_21_6(LevelStorageSource.LevelStorageAccess levelAccess, DataFixer fixerUpper, PlayerDataStorage original, Map<UUID, ? extends PlayerDataEntry> sessions) {
        super(levelAccess, fixerUpper, original, sessions);
    }

    public Optional<CompoundTag> load(String name, String uuid, ProblemReporter reporter) {
        return this.load(name, uuid, UUID.fromString(uuid), reporter);
    }

    public Optional<CompoundTag> load(String name, String uuid, UUID player, ProblemReporter reporter) {
        return this.loadPlayerData(player, () -> this.loadOriginal(name, uuid, reporter));
    }

    @Override
    @NotNull
    public Optional<CompoundTag> loadOriginal(@NotNull UUID player, @NotNull String playerName) {
        return this.loadOriginal(playerName, player.toString(), ProblemReporter.DISCARDING);
    }

    @SuppressWarnings("unchecked")
    private Optional<CompoundTag> loadOriginal(String name, String uuid, ProblemReporter reporter) {
        return (Optional<CompoundTag>) PlayerDataStorageProxy.INSTANCE.load$1(this.original, name, uuid, reporter);
    }
}
