package com.YqIl1.yqils_arknights.item.custom;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

// Any "item with skill" that can be given skill points from outside (e.g. Quick Combat Ration).
// ActivatableSkillItem implements it via util/SkillPoints; Lappland's blade (hit counter) and Ifrit's flamethrower
// (charge regen) implement it their own way. Server side only.
public interface SkillPointItem {
    void gainSkillPoints(ItemStack stack, Level level, Player player, float amount);
}
