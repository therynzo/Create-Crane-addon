package com.createcrane;

import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;


/** Cuts one link (click the Redstone Link) or all remote links of a board (click the board). */
public class LinkCutterItem extends Item {
    public LinkCutterItem(Properties properties) {
        super(properties);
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

        int count = 1;
        if (level.getBlockEntity(pos) instanceof LinkedBlockEntity source) {
            count = source.cutAll();
        } else {
            LinkedBlockEntity source = LinkedBlockEntity.sourceOf(level, pos);
            if (source != null)
                source.cut(pos);
            else
                LinkedBlockEntity.blank(level, pos);
        }
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.7f, 1.3f);
        player.displayClientMessage(Component.translatable("message.createcrane.cut", count), true);
        return InteractionResult.CONSUME;
    }
}
