package com.YqIl1.yqils_arknights.util;

import com.YqIl1.yqils_arknights.attribute.ModAttributes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

// Skill points (SP) of a skill weapon, stored on the stack as a real value that recovers at a rate (SP/s).
//
// NBT "yqils_arknights:skill_points" = { sp: SP at time t, t: game time, r: SP per second since t }.
// Current SP = sp + r * (now - t) / 20, capped at the max -- so the value climbs without rewriting NBT every
// tick (constant NBT churn re-triggers vanilla's equipment-change logic: re-equip bob, attribute reapply).
// The stack is only rewritten when something changes: SP spent/added, or the rate changes (recovery paused
// by the skill's own effect, the holder's skill_recovery attribute changed...). A stack with no data is full.
//
// External API (all server side; SP values are in "seconds" of the base 1 SP/s rate):
//   get / isFull, set / add (instant SP gain or drain), setRate (normally driven by ActivatableSkillItem
//   #tickSkillPoints from the player tick), recoveryRate (holder's skill_recovery attribute, default 1.0).
public final class SkillPoints {
    public static final String KEY = "yqils_arknights:skill_points";
    private static final float EPSILON = 1.0E-4F;

    private SkillPoints() {
    }

    @Nullable
    private static CompoundTag data(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(KEY) ? tag.getCompound(KEY) : null;
    }

    public static float get(ItemStack stack, Level level, float max) {
        CompoundTag d = data(stack);
        if (d == null) return max;
        long dt = Math.max(0L, level.getGameTime() - d.getLong("t"));
        return Mth.clamp(d.getFloat("sp") + d.getFloat("r") * dt / 20.0F, 0.0F, max);
    }

    public static boolean isFull(ItemStack stack, Level level, float max) {
        return get(stack, level, max) >= max - EPSILON;
    }

    // SP per second currently stored on the stack (1.0 if it has no data yet).
    public static float storedRate(ItemStack stack) {
        CompoundTag d = data(stack);
        return d != null ? d.getFloat("r") : 1.0F;
    }

    private static void write(ItemStack stack, Level level, float sp, float rate) {
        CompoundTag d = new CompoundTag();
        d.putFloat("sp", sp);
        d.putLong("t", level.getGameTime());
        d.putFloat("r", rate);
        stack.getOrCreateTag().put(KEY, d);
    }

    public static void set(ItemStack stack, Level level, float max, float value) {
        if (level.isClientSide) return;
        write(stack, level, Mth.clamp(value, 0.0F, max), storedRate(stack));
    }

    public static void add(ItemStack stack, Level level, float max, float amount) {
        set(stack, level, max, get(stack, level, max) + amount);
    }

    // Changes the recovery rate from now on; no-op (no NBT write) if it's unchanged.
    public static void setRate(ItemStack stack, Level level, float max, float rate) {
        if (level.isClientSide) return;
        CompoundTag d = data(stack);
        if (d == null && Math.abs(rate - 1.0F) < EPSILON) return; // full, default rate: nothing to store
        if (d != null && Math.abs(d.getFloat("r") - rate) < EPSILON) return;
        write(stack, level, get(stack, level, max), rate);
    }

    // The holder's SP recovery speed (skill_recovery attribute; 1.0 for holders without it).
    public static float recoveryRate(@Nullable LivingEntity holder) {
        Attribute attribute = ModAttributes.SKILL_RECOVERY.get();
        if (holder == null || !holder.getAttributes().hasAttribute(attribute)) return 1.0F;
        return (float) holder.getAttributeValue(attribute);
    }
}
