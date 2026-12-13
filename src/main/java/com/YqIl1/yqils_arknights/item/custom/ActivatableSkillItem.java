package com.YqIl1.yqils_arknights.item.custom;

import com.YqIl1.yqils_arknights.sound.ModSound;
import com.YqIl1.yqils_arknights.util.TimedActivation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

// Implemented by items whose skill is "grant an effect, then go on a cooldown that starts once the
// effect ends" (Mlynar's Newspaper, Eyjafjalla's Wand, NC Deer Fan, Nearl's Shield). Each item just
// declares its own effect/durations/NBT key; the actual activate-if-ready logic lives here ONCE
// (backed by TimedActivation, same as before), so items don't each reimplement it. This also lets
// something like PRTSItem trigger every ready skill across a player's inventory generically, without
// needing to know each item's individual activation trigger. Players trigger it with the skill key (onSkillKey).
public interface ActivatableSkillItem extends SkillPointItem {
    String SKILL_KEY_NAME = "key.yqils_arknights.activate_skill";

    // The player's current skill-key binding as a tooltip argument ("R" by default). A keybind component is
    // resolved on the client when drawn, so this is safe to build in common code and follows rebinding.
    static net.minecraft.network.chat.Component skillKeyText() {
        return net.minecraft.network.chat.Component.keybind(SKILL_KEY_NAME);
    }

    RegistryObject<MobEffect> getSkillEffect();

    int getSkillDurationTicks();

    int getSkillCooldownTicks();

    String getSkillLastUsedKey();

    // Optional -- null means no sound plays on activation.
    default RegistryObject<net.minecraft.sounds.SoundEvent> getSkillSound() {
        return ModSound.MLYNAR_POWER;
    }

    // True if the skill's effect is a buff on the user, so SP recovery is paused while it's active. Skills whose "effect" lands on others (Texas's Stun) or that
    // have none (Typhon) override this to false.
    default boolean pausesWhileEffectActive() {
        return true;
    }

    default net.minecraft.world.effect.MobEffect pausingEffect() {
        return pausesWhileEffectActive() && getSkillEffect() != null ? getSkillEffect().get() : null;
    }

    // ---- Skill points (util/SkillPoints): max SP = cooldown seconds, recovers at the holder's skill_recovery
    // rate (1 SP/s base), paused while isSkillRecoveryPaused (by default: the holder has the skill's own buff).

    default float getSkillMaxSp() {
        return getSkillCooldownTicks() / 20.0F;
    }

    default boolean isSkillRecoveryPaused(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity holder) {
        net.minecraft.world.effect.MobEffect effect = pausingEffect();
        return holder != null && effect != null && holder.hasEffect(effect);
    }

    default float skillPoints(ItemStack stack, Level level) {
        return com.YqIl1.yqils_arknights.util.SkillPoints.get(stack, level, getSkillMaxSp());
    }

    default boolean isSkillReady(ItemStack stack, Level level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity holder) {
        return !isSkillRecoveryPaused(stack, holder)
                && com.YqIl1.yqils_arknights.util.SkillPoints.isFull(stack, level, getSkillMaxSp());
    }

    // Whole SP for the crosshair counter (holder kept for the existing callers; SP itself is on the stack).
    default int skillElapsedSeconds(ItemStack stack, Level level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity holder) {
        return (int) Math.floor(skillPoints(stack, level) + 1.0E-4F);
    }

    // Server, every player tick for each carried skill item (ModEventHandlers#onSkillPointsTick): keeps the
    // stored recovery rate in sync with pause state and the holder's skill_recovery attribute.
    default void tickSkillPoints(ItemStack stack, Level level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity holder) {
        float rate = isSkillRecoveryPaused(stack, holder) ? 0.0F : com.YqIl1.yqils_arknights.util.SkillPoints.recoveryRate(holder);
        com.YqIl1.yqils_arknights.util.SkillPoints.setRate(stack, level, getSkillMaxSp(), rate);
    }

    @Override
    default void gainSkillPoints(ItemStack stack, Level level, Player player, float amount) {
        com.YqIl1.yqils_arknights.util.SkillPoints.add(stack, level, getSkillMaxSp(), amount);
    }

    // SP -> 0 on activation (call after applying the skill's effect, so recovery is paused right away).
    default void spendSkillPoints(ItemStack stack, Level level, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity holder) {
        com.YqIl1.yqils_arknights.util.SkillPoints.set(stack, level, getSkillMaxSp(), 0.0F);
        tickSkillPoints(stack, level, holder);
    }

    // Called when the player presses the skill key (default R) with this item in hand (server side).
    // Most weapons just activate; Typhon's Greatbow overrides this to toggle (a second press ends the skill).
    default void onSkillKey(ItemStack stack, net.minecraft.server.level.ServerLevel level, Player player) {
        activateSkill(stack, level, player);
    }

    // Activates the skill if it's currently off cooldown (server-side only). Returns true if it
    // actually activated, false if it was still on cooldown -- callers that just want to fire every
    // ready skill can ignore the return value.
    default boolean activateSkill(ItemStack stack, Level level, Player player) {
        if (level.isClientSide || !isSkillReady(stack, level, player)) {
            return false;
        }

        player.addEffect(new MobEffectInstance(getSkillEffect().get(), getSkillDurationTicks(), 0));
        spendSkillPoints(stack, level, player);

        RegistryObject<net.minecraft.sounds.SoundEvent> sound = getSkillSound();
        if (sound != null) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), sound.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return true;
    }
}
