package com.YqIl1.yqils_arknights.item.custom;

import com.YqIl1.yqils_arknights.util.TooltipLines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// Quick Combat Ration: food (6 hunger, 0.6 saturation, fast). On eating, only the CURRENT skill weapon gains SP:
// SP_BASE + SP_PER_SKILL_ITEM for every other skill item the player carries (inventory + off hand).
// Current weapon = the skill item in the other hand (the ration is in one hand while eating); if there is none,
// the skill item in the hotbar closest to the selected slot. No skill weapon -> just food.
public class QuickCombatRationItem extends Item {
    public static final float SP_BASE = 3.0F;
    public static final float SP_PER_SKILL_ITEM = 3.0F;

    public QuickCombatRationItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof Player player) {
            ItemStack target = currentSkillWeapon(player);
            if (!target.isEmpty() && target.getItem() instanceof SkillPointItem skill) {
                int others = countSkillItems(player) - 1;
                skill.gainSkillPoints(target, level, player, SP_BASE + SP_PER_SKILL_ITEM * Math.max(0, others));
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }

    private static ItemStack currentSkillWeapon(Player player) {
        InteractionHand eating = player.getUsedItemHand();
        ItemStack other = player.getItemInHand(eating == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (other.getItem() instanceof SkillPointItem) return other;
        Inventory inv = player.getInventory();
        int selected = inv.selected;
        for (int d = 1; d < Inventory.getSelectionSize(); d++) {
            for (int slot : new int[]{selected - d, selected + d}) {
                if (slot >= 0 && slot < Inventory.getSelectionSize()
                        && inv.items.get(slot).getItem() instanceof SkillPointItem) {
                    return inv.items.get(slot);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static int countSkillItems(Player player) {
        Inventory inv = player.getInventory();
        int n = 0;
        for (List<ItemStack> list : List.of(inv.items, inv.offhand)) {
            for (ItemStack s : list) {
                if (s.getItem() instanceof SkillPointItem) n++;
            }
        }
        return n;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipLines.add(tooltip, "item.yqils_arknights.quick_combat_ration.description");
        TooltipLines.addStyled(tooltip, net.minecraft.ChatFormatting.GRAY, "item.yqils_arknights.quick_combat_ration.lore");
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
