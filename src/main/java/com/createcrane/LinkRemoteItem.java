package com.createcrane;

import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Right-click a dashboard or throttle box to read its parts, shift + scroll to pick one,
 * then right-click a Create Redstone Link to make it the receiver.
 */
public class LinkRemoteItem extends Item {
    /** One choosable control: which block it is on and which signal it is. */
    public record Entry(LinkedBlockEntity source, Channel channel) {
    }

    public LinkRemoteItem(Properties properties) {
        super(properties);
    }

    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** The bound block, or null. */
    public static BlockPos boundPos(ItemStack stack) {
        CompoundTag tag = data(stack);
        return tag.contains("X") ? new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")) : null;
    }

    /** Every control on the bound block, including all joined dashboard sections. */
    public static List<Entry> entries(Level level, BlockPos bound) {
        List<Entry> entries = new ArrayList<>();
        if (bound == null || !(level.getBlockEntity(bound) instanceof LinkedBlockEntity source))
            return entries;
        List<? extends LinkedBlockEntity> sections =
                source instanceof DashboardBlockEntity dashboard ? dashboard.row() : List.of(source);
        for (LinkedBlockEntity section : sections)
            for (int id : section.activeChannels())
                entries.add(new Entry(section, Channel.values()[id]));
        return entries;
    }

    public static Entry selected(Level level, ItemStack stack) {
        List<Entry> entries = entries(level, boundPos(stack));
        return entries.isEmpty() ? null : entries.get(Math.floorMod(data(stack).getInt("Selected"), entries.size()));
    }

    public static Component name(Channel channel) {
        return Component.translatable("channel.createcrane." + channel.name().toLowerCase(Locale.ROOT));
    }

    public static void cycle(Player player, ItemStack stack, int step) {
        List<Entry> entries = entries(player.level(), boundPos(stack));
        if (entries.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.createcrane.remote_unbound"), true);
            return;
        }
        int next = Math.floorMod(data(stack).getInt("Selected") + step, entries.size());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Selected", next));
        player.displayClientMessage(Component.translatable("message.createcrane.selected",
                name(entries.get(next).channel()), next + 1, entries.size()), true);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        boolean isSource = level.getBlockEntity(pos) instanceof LinkedBlockEntity;
        boolean isReceiver = level.getBlockState(pos).getBlock() instanceof RedstoneLinkBlock;
        if (player == null || (!isSource && !isReceiver))
            return InteractionResult.PASS;
        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        if (isSource) {
            List<Entry> entries = entries(level, pos);
            if (entries.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.createcrane.empty"), true);
                return InteractionResult.CONSUME;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.putInt("X", pos.getX());
                tag.putInt("Y", pos.getY());
                tag.putInt("Z", pos.getZ());
                tag.putInt("Selected", 0);
            });
            player.displayClientMessage(Component.translatable("message.createcrane.bound",
                    entries.size(), name(entries.get(0).channel())), true);
        } else {
            Entry entry = selected(level, stack);
            if (entry == null) {
                player.displayClientMessage(Component.translatable("message.createcrane.remote_unbound"), true);
                return InteractionResult.CONSUME;
            }
            if (!entry.source().link(pos, entry.channel()))
                return InteractionResult.CONSUME;
            player.displayClientMessage(Component.translatable("message.createcrane.linked", name(entry.channel())), true);
        }
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                stack.remove(DataComponents.CUSTOM_DATA);
                player.displayClientMessage(Component.translatable("message.createcrane.cleared"), true);
            } else {
                cycle(player, stack, 1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
