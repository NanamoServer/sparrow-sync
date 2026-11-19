package net.momirealms.sparrow.sync.util;

import com.mojang.serialization.Dynamic;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.momirealms.sparrow.nbt.CompoundTag;
import net.momirealms.sparrow.nbt.ListTag;
import net.momirealms.sparrow.nbt.NBT;
import net.momirealms.sparrow.nbt.Tag;
import net.momirealms.sparrow.nbt.codec.NBTOps;
import net.momirealms.sparrow.sync.snapshot.codec.ops.MinecraftRegistryOps;
import net.momirealms.sparrow.sync.snapshot.data.CaptureMode;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class ItemCodec {
    private static final String SLOT_KEY = "slot";
    private static final int MAX_CODEC_COUNT = 99;   // vanilla 物品 CODEC 的 count 值域上限

    private ItemCodec() {
    }

    /** 在线固定数量与组件; 离线只借用到同一最终保存任务的 encode 结束. */
    @NotNull
    public static ItemStack[] captureItems(@NotNull Container container, @NotNull CaptureMode mode) {
        ItemStack[] items = new ItemStack[container.getContainerSize()];
        for (int slot = 0; slot < items.length; slot++) {
            ItemStack item = container.getItem(slot);
            if (!item.isEmpty()) {
                items[slot] = mode == CaptureMode.OFFLINE ? item : item.copy();
            }
        }
        return items;
    }

    /**
     * 预热 ITEM_STACK 的 DFU 规则构建, 服务器启动后调用一次.
     * 规则按版本对惰性构建且耗时秒级, 不预热则首个旧版快照会把解码线程卡住.
     */
    public static void warmUp() {
        DataFixers.optimize(Set.of(References.ITEM_STACK));
    }

    /**
     * 把单个物品编码为 sparrow NBT compound.
     * 超出 CODEC 值域的堆叠数被钳制到 99.
     *
     * @throws IllegalStateException 当物品无法被本服的物品 CODEC 编码时
     */
    @NotNull
    public static CompoundTag saveItem(@NotNull ItemStack item) {
        // OFFLINE 可能借用原物品, 钳制只允许修改临时副本.
        ItemStack encoded = item.getCount() > MAX_CODEC_COUNT ? item.copyWithCount(MAX_CODEC_COUNT) : item;
        Tag tag = ItemStack.CODEC.encodeStart(MinecraftRegistryOps.sparrowNbt(), encoded)
                .getOrThrow(message -> new IllegalStateException("failed to encode item " + item.getItem() + ": " + message));
        if (!(tag instanceof CompoundTag compound)) {
            throw new IllegalStateException("item " + item.getItem() + " encoded to non-compound tag");
        }
        return compound;
    }

    /**
     * 把物品数组编码为稀疏物品列表, null 与空气槽位不落盘.
     */
    @NotNull
    public static ListTag saveItems(@Nullable ItemStack @NotNull [] items) {
        ListTag list = NBT.createList();
        for (int i = 0; i < items.length; i++) {
            ItemStack item = items[i];
            if (item == null || item.isEmpty()) continue;
            CompoundTag compound = saveItem(item);
            compound.putInt(SLOT_KEY, i);
            list.add(compound);
        }
        return list;
    }

    /** 把标准容器编码为原版 {@code ItemStackWithSlot} 使用的稀疏列表. */
    @NotNull
    public static ListTag saveNativeItems(@Nullable ItemStack @NotNull [] items) {
        ListTag list = NBT.createList();
        for (int i = 0; i < items.length; i++) {
            ItemStack item = items[i];
            if (item == null || item.isEmpty()) continue;
            CompoundTag compound = saveItem(item);
            compound.putByte("Slot", (byte) i);
            list.add(compound);
        }
        return list;
    }

    /**
     * 解析单个物品, 需要时先做跨版本升级.
     * 本服读不懂的内容按原版读档的做法剥离, 连可用部分都没有时返回 null.
     *
     * @param dataVersion 容器 Tag 记录的 Minecraft data version, 物品自身的 DataVersion 优先, 0 表示未知则跳过升级
     * @param onUnreadable 接收本服读不懂的内容的描述, 物品完整可读时不调用
     * @throws IOException 当数据来自更高版本时
     */
    @Nullable
    public static ItemStack loadItem(@NotNull CompoundTag tag, int dataVersion, @NotNull Consumer<String> onUnreadable) throws IOException {
        dataVersion = tag.getInt("DataVersion", dataVersion);
        int current = VersionHelper.WORLD_VERSION;
        if (dataVersion > current) {
            throw new IOException("item data version " + dataVersion + " is newer than this server (" + current + ")");
        }
        Tag itemTag = tag;
        if (dataVersion > 0 && dataVersion < current) {
            itemTag = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NBTOps.INSTANCE, itemTag), dataVersion, current).getValue();
        }
        return ItemStack.CODEC.parse(MinecraftRegistryOps.sparrowNbt(), itemTag).resultOrPartial(onUnreadable).orElse(null);
    }

    /**
     * 解析稀疏物品列表为定长数组, 越界或冲突的物品重排进空槽.
     * 单件物品里本服读不懂的内容记入结果, 其余物品照常载入.
     *
     * @param size 数据写入时的容器大小
     * @throws IOException 当任一条目结构损坏或来自更高版本时
     */
    @NotNull
    public static LoadedItems loadItems(@NotNull ListTag list, int size, int dataVersion) throws IOException {
        ItemStack[] items = new ItemStack[size];
        List<ItemStack> overflow = new ArrayList<>();
        List<Unreadable> unreadable = new ArrayList<>();
        int listSize = list.size();
        for (int i = 0; i < listSize; i++) {
            CompoundTag itemTag = list.getCompound(i);
            if (itemTag == null) {
                throw new IOException("item entry " + i + " is not a compound");
            }
            int slot = itemTag.getInt(SLOT_KEY, i);
            ItemStack item = loadItem(itemTag, dataVersion, message -> unreadable.add(new Unreadable(slot, itemTag.getString("id"), message)));
            // 整件都读不懂的物品没有可用部分, 槽位留空
            if (item == null) continue;

            if (slot >= 0 && slot < size && items[slot] == null) {
                items[slot] = item;
            } else {
                overflow.add(item);
            }
        }
        LoadedItems placed = place(items, overflow);
        return new LoadedItems(placed.items(), placed.dropped(), unreadable);
    }

    /**
     * 把物品数组适配到目标大小, 超出目标的物品重排进空槽. 跨版本容器大小不同时在应用侧调用.
     */
    @NotNull
    public static LoadedItems fit(@Nullable ItemStack @NotNull [] items, int targetSize) {
        if (items.length == targetSize) return new LoadedItems(items, 0);
        ItemStack[] fitted = new ItemStack[targetSize];
        List<ItemStack> overflow = new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            ItemStack item = items[i];
            if (item == null) continue;
            if (i < targetSize) {
                fitted[i] = item;
            } else {
                overflow.add(item);
            }
        }
        return place(fitted, overflow);
    }

    // 溢出物品依序填入空槽, 仍放不下的数量由应用侧告警.
    private static LoadedItems place(@Nullable ItemStack[] items, List<ItemStack> overflow) {
        int dropped = 0;
        int cursor = 0;
        int overflowSize = overflow.size();
        for (int i = 0; i < overflowSize; i++) {
            while (cursor < items.length && items[cursor] != null) {
                cursor++;
            }
            if (cursor >= items.length) {
                dropped = overflowSize - i;
                break;
            }
            items[cursor] = overflow.get(i);
        }
        return new LoadedItems(items, dropped);
    }

    /**
     * 物品列表的解析结果.
     *
     * @param items   按槽位排列的物品, 空槽为 null
     * @param dropped 重排后仍放不下而被丢弃的物品数
     * @param unreadable 解析时被剥离或整件丢弃的内容, 由应用侧告警
     */
    public record LoadedItems(@Nullable ItemStack @NotNull [] items, int dropped, @NotNull List<Unreadable> unreadable) {

        public LoadedItems(@Nullable ItemStack @NotNull [] items, int dropped) {
            this(items, dropped, List.of());
        }
    }

    /**
     * 一件物品里本服读不懂的内容.
     *
     * @param slot   物品在快照中的槽位
     * @param id     物品 ID
     * @param detail 物品 CODEC 给出的失败原因
     */
    public record Unreadable(int slot, @NotNull String id, @NotNull String detail) {
    }
}
