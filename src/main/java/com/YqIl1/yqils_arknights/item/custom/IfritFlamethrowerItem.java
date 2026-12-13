package com.YqIl1.yqils_arknights.item.custom;

import com.YqIl1.yqils_arknights.effect.ModEffects;
import com.YqIl1.yqils_arknights.effect.custom.ImmolationEffect;
import com.YqIl1.yqils_arknights.sound.ModSound;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeMod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class IfritFlamethrowerItem extends Item implements CrosshairCounterItem, SkillPointItem {
    private static final double CONE_HALF_ANGLE_DEGREES = 30.0;
    // Damage interval follows attack speed like a melee swing: 20 / ATTACK_SPEED ticks. The flamethrower has
    // 2.5 attack speed (4.0 base - 1.5), so 8 ticks = 2.5 hits/sec by default.
    private static final double ATTACK_SPEED_BONUS = -1.5D;
    private static final int IGNITE_SECONDS = 3;
    private static final int PARTICLE_STEPS = 6; // clusters spaced along the stream, from face to max range
    private static final int PARTICLES_PER_STEP = 2;

    // Skill effect: the next damage application after activation deals 250% damage and applies
    // Immolation (3s) to everything it hits, then reverts to normal until the skill fires again.
    private static final float BOOSTED_DAMAGE_MULTIPLIER = 2.5F;
    public static final int IMMOLATION_DURATION_TICKS = 60; // 3s
    private static final float IMMOLATION_DAMAGE_PERCENT = 0.33F; // of the attacker's ATTACK_DAMAGE at apply time
    public static final float BURN_INJURY_PERCENT = 0.08F; // Babel burn injury, of the damage dealt (spray + Immolation)
    private static final String PENDING_BOOST_KEY = "yqils_arknights:flamethrower_pending_boost";


    public static final int MAX_CHARGES = 3;
    public static final int CHARGE_COOLDOWN_TICKS = 140; // 7s per charge
    public static final int CHARGE_COOLDOWN_SECONDS = CHARGE_COOLDOWN_TICKS / 20;
    private static final String CHARGES_KEY = "yqils_arknights:flamethrower_charges";
    private static final String LAST_REGEN_TICK_KEY = "yqils_arknights:flamethrower_last_regen";

    // Durability doubles as "fuel": drains 3/sec while firing, blocks use once it's down to 1 so it
    // can never actually break through this drain, and recovers 1/sec while idle (2/sec once above
    // half of max durability).
    private static final int DURABILITY_DRAIN_INTERVAL_TICKS = 20; // 1s
    private static final int DURABILITY_RECOVER_INTERVAL_TICKS = 20; // 1s
    private static final int MAX_DURABILITY = 48;
    private static final int DURABILITY_FAST_RECOVER_THRESHOLD = MAX_DURABILITY/2;
    private static final int MIN_DURABILITY_TO_USE = 4;
    private static final int EMPTY_COOLDOWN_TICKS = 200; // 10s, applied when forced to stop from low durability
    private static final String LAST_DURABILITY_RECOVER_TICK_KEY = "yqils_arknights:flamethrower_last_durability_recover";

    private static int getRemainingDurability(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamageValue();
    }

    @Override
    public void appendHoverText(ItemStack p_41421_, @Nullable Level p_41422_, List<Component> components, TooltipFlag p_41424_) {
        com.YqIl1.yqils_arknights.util.TooltipLines.add(components, "item.yqils_arknights.ifrit_flamethrower.description");
        super.appendHoverText(p_41421_, p_41422_, components, p_41424_);
    }

    private static void tickDurabilityRecovery(ItemStack stack, Level level, Entity entity) {
        boolean isBeingUsed = entity instanceof LivingEntity livingEntity
                && livingEntity.isUsingItem()
                && livingEntity.getUseItem() == stack;
        if (isBeingUsed) {
            return;
        }

        int remaining = getRemainingDurability(stack);
        if (remaining >= stack.getMaxDamage()) {
            return;
        }

        CompoundTag tag = stack.getOrCreateTag();
        long lastRecover = tag.getLong(LAST_DURABILITY_RECOVER_TICK_KEY);
        long elapsed = level.getGameTime() - lastRecover;
        if (elapsed >= DURABILITY_RECOVER_INTERVAL_TICKS) {
            int amount = remaining > DURABILITY_FAST_RECOVER_THRESHOLD ? 2 : 1;
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - amount));
            tag.putLong(LAST_DURABILITY_RECOVER_TICK_KEY, level.getGameTime());
        }
    }

    public static int getCharges(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CHARGES_KEY)) return MAX_CHARGES;
        return tag.getInt(CHARGES_KEY);
    }

    // Seconds elapsed toward the *next* charge -- capped/shown as full once at MAX_CHARGES,
    // since there's nothing left to regenerate toward.
    public static int getRegenElapsedSeconds(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return CHARGE_COOLDOWN_SECONDS;
        int charges = tag.contains(CHARGES_KEY) ? tag.getInt(CHARGES_KEY) : MAX_CHARGES;
        if (charges >= MAX_CHARGES) return CHARGE_COOLDOWN_SECONDS;
        long elapsedTicks = level.getGameTime() - tag.getLong(LAST_REGEN_TICK_KEY);
        long elapsedSeconds = elapsedTicks / 20;
        return (int) Math.min(elapsedSeconds, CHARGE_COOLDOWN_SECONDS);
    }

    // External SP (e.g. Quick Combat Ration): each point = 1 second of charge regen (carries over to the next
    // charge, up to MAX_CHARGES). Nothing happens when already full.
    @Override
    public void gainSkillPoints(ItemStack stack, Level level, Player player, float amount) {
        if (level.isClientSide || getCharges(stack) >= MAX_CHARGES || amount <= 0) return;
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains(CHARGES_KEY)) tag.putInt(CHARGES_KEY, MAX_CHARGES);
        tag.putLong(LAST_REGEN_TICK_KEY, tag.getLong(LAST_REGEN_TICK_KEY) - Math.round(amount * 20));
        tickChargeRegen(stack, level);
    }

    private static void tickChargeRegen(ItemStack stack, Level level) {
        CompoundTag tag = stack.getOrCreateTag();
        int charges = tag.contains(CHARGES_KEY) ? tag.getInt(CHARGES_KEY) : MAX_CHARGES;

        if (charges >= MAX_CHARGES) {
            return;
        }

        long lastRegen = tag.getLong(LAST_REGEN_TICK_KEY);
        long elapsed = level.getGameTime() - lastRegen;
        if (elapsed >= CHARGE_COOLDOWN_TICKS) {
            int gained = (int) (elapsed / CHARGE_COOLDOWN_TICKS);
            tag.putInt(CHARGES_KEY, Math.min(MAX_CHARGES, charges + gained));
            tag.putLong(LAST_REGEN_TICK_KEY, lastRegen + (long) gained * CHARGE_COOLDOWN_TICKS);
        }
    }

    // Flags the next damage application (in onUseTick) to be boosted -- actually applying the
    // damage/effect happens there, since that's where the target list is already being built.
    private static void activateSkill(Level level, LivingEntity entity, ItemStack stack) {
        stack.getOrCreateTag().putBoolean(PENDING_BOOST_KEY, true);
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                ModSound.IFRIT_FLAMETHROWER_POWER.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slot, isSelected);
        if (!level.isClientSide) {
            tickChargeRegen(stack, level);
            tickDurabilityRecovery(stack, level, entity);
        }
    }

    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }


    public IfritFlamethrowerItem(Properties p_41383_) {
        super(p_41383_.rarity(Rarity.EPIC).stacksTo(1).durability(MAX_DURABILITY));
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                BASE_ATTACK_DAMAGE_UUID, "Base attack damage", 3.0D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(
                BASE_ATTACK_SPEED_UUID, "Base attack speed", ATTACK_SPEED_BONUS, AttributeModifier.Operation.ADDITION));
        this.defaultModifiers = builder.build();
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.defaultModifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 2000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand interactionHand) {
        ItemStack stack = player.getItemInHand(interactionHand);
        if (getRemainingDurability(stack) <= MIN_DURABILITY_TO_USE) {
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(interactionHand);
        return InteractionResultHolder.success(stack);
    }

    // Called every tick while held-down use continues -- this is where the actual flamethrower
    // damage happens. Cone range matches the entity's own current reach attribute, so effects
    // like Unbrilliant Glory's reach boost extend this too.
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide) {
            return;
        }

        if (remainingUseDuration % DURABILITY_DRAIN_INTERVAL_TICKS == 0) {
            if (getRemainingDurability(stack) <= MIN_DURABILITY_TO_USE) {
                entity.stopUsingItem();
                if (entity instanceof Player player && !player.getCooldowns().isOnCooldown(this)) {
                    player.getCooldowns().addCooldown(this, EMPTY_COOLDOWN_TICKS);
                }
                return;
            }
            stack.hurtAndBreak(3, entity, player -> player.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }

        int interval = damageIntervalTicks(entity);
        int elapsed = this.getUseDuration(stack) - remainingUseDuration;
        boolean attackTick = elapsed % interval == 0;

        if (attackTick) {
            tryActivateSkill(level, entity, stack);
        }

        double range = entity.getAttributeValue(ForgeMod.ENTITY_REACH.get())+9;
        Vec3 lookVec = entity.getLookAngle();

        // The flame stream shows the whole time the trigger is held; damage lands every `interval` ticks.
        spawnFlameStream(level, entity, lookVec, range);

        if (!attackTick) {
            return;
        }

        double cosThreshold = Math.cos(Math.toRadians(CONE_HALF_ANGLE_DEGREES));

        List<LivingEntity> targets = level.getEntitiesOfClass(
                LivingEntity.class,
                entity.getBoundingBox().inflate(range),
                // Same target rule as Texas's Sword Rain (SkillTargeting): never your own creatures, other players
                // and their creatures only with PvP. A non-player wielder hits anything but itself.
                target -> target != entity && target.isAlive()
                        && (!(entity instanceof net.minecraft.world.entity.player.Player p)
                            || com.YqIl1.yqils_arknights.util.SkillTargeting.canSkillHit(p, target))
        );

        CompoundTag tag = stack.getOrCreateTag();
        boolean boosted = tag.getBoolean(PENDING_BOOST_KEY);
        float baseDamage = (float) entity.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float damage = boosted ? baseDamage * BOOSTED_DAMAGE_MULTIPLIER : baseDamage;
        float immolationDamage = (float) entity.getAttributeValue(Attributes.ATTACK_DAMAGE) * IMMOLATION_DAMAGE_PERCENT;

        SoundEvent rangedSound = boosted
                ? ModSound.IFRIT_FLAMETHROWER_POWER_RANGED.get()
                : ModSound.IFRIT_FLAMETHROWER_RANGED.get();
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                rangedSound, SoundSource.PLAYERS, 1.0F, 1.0F);

        for (LivingEntity target : targets) {
            Vec3 toTarget = target.position().subtract(entity.position()).normalize();
            if (lookVec.dot(toTarget) >= cosThreshold) {
                // The interval already sets the hit rate, so don't let the target's hurt cooldown swallow hits.
                target.invulnerableTime = 0;
                if (target.hurt(entity.damageSources().indirectMagic(entity, entity), damage)) {
                    target.setSecondsOnFire(IGNITE_SECONDS); // re-applied every hit, so it burns while you spray + 3 s
                    // Babel: 灼燃损伤 (burn elemental injury) = 8% of the damage dealt (boosted hits included)
                    com.YqIl1.yqils_arknights.util.BabelElemental.burn(target, entity, damage * BURN_INJURY_PERCENT);
                }
                if (boosted) {
                    target.getPersistentData().putFloat(ImmolationEffect.SOURCE_DAMAGE_KEY, immolationDamage);
                    target.getPersistentData().putUUID(ImmolationEffect.SOURCE_UUID_KEY, entity.getUUID());
                    target.addEffect(new MobEffectInstance(ModEffects.IMMOLATION.get(), IMMOLATION_DURATION_TICKS, 0));
                }
            }
        }

        if (boosted) {
            tag.putBoolean(PENDING_BOOST_KEY, false);
        }
    }

    // Consumes a banked charge and fires the skill. Called on the same damage-interval cadence
    // as the damage loop, so banked charges drain one per damage tick instead of all at once.
    private static void tryActivateSkill(Level level, LivingEntity entity, ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        int charges = tag.contains(CHARGES_KEY) ? tag.getInt(CHARGES_KEY) : MAX_CHARGES;
        if (charges <= 0) {
            return;
        }

        tag.putInt(CHARGES_KEY, charges - 1);
        if (charges == MAX_CHARGES) {
            tag.putLong(LAST_REGEN_TICK_KEY, level.getGameTime());
        }

        activateSkill(level, entity, stack);
    }

    // Every tick (not throttled like damage), spawns clusters of flame particles sampled along the
    // look direction out to range, giving a segmented "jet" visual. Broadcast server-side so every
    // nearby player sees it, not just whoever's holding the item.
    private static void spawnFlameStream(Level level, LivingEntity entity, Vec3 lookVec, double range) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        // Offset below eye level so the stream doesn't render straight down the player's own sightline
        Vec3 origin = entity.getEyePosition().add(0, -0.2, 0);
        for (int i = 1; i <= PARTICLE_STEPS; i++) {
            double distance = range * i / PARTICLE_STEPS;
            Vec3 point = origin.add(lookVec.scale(distance));
            serverLevel.sendParticles(ParticleTypes.FLAME,
                    point.x, point.y, point.z,
                    PARTICLES_PER_STEP, 0.15, 0.15, 0.15, 0.01);
        }
    }

    @Override
    public String getCrosshairCounterText(ItemStack stack, Level level) {
        return getRegenElapsedSeconds(stack, level) + "/" + CHARGE_COOLDOWN_SECONDS;
    }

    @Override
    public String getCrosshairSecondaryText(ItemStack stack, Level level) {
        return String.valueOf(getCharges(stack));
    }

    // PlayerRenderer only consults getUseAnimation() while actively using the item (right-click held);
    // this hook covers the idle-hold case, giving it trident's throw-ready stance at rest too.
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new ClientHandler());
    }

    // Isolated in its own nested class -- and only ever touched from inside initializeClient() above,
    // which Forge only calls client-side -- so this is the only place HumanoidModel gets resolved.
    // Referencing it as a field directly on IfritFlamethrowerItem (a common class, loaded on dedicated
    // servers too) crashes with "attempted to load class ... for invalid dist DEDICATED_SERVER".
    private static final class ClientHandler implements IClientItemExtensions {
        // Same base angles as vanilla's CROSSBOW_HOLD (AnimationUtils.animateCrossbowHold), just
        // without the "+ head.yRot" / "+ head.xRot" terms that make that pose track the player's view.
        private static final HumanoidModel.ArmPose FLAMETHROWER_HOLD = HumanoidModel.ArmPose.create(
                "yqils_arknights:flamethrower_hold", true,
                (model, entity, arm) -> {
                    boolean mainHand = arm == entity.getMainArm();
                    ModelPart primary = mainHand ? model.rightArm : model.leftArm;
                    ModelPart offhand = mainHand ? model.leftArm : model.rightArm;
                    primary.yRot = mainHand ? -0.3F : 0.3F;
                    offhand.yRot = mainHand ? 0.6F : -0.6F;
                    primary.xRot = -0.5F;
                    offhand.xRot = -0.5F;
                });

        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            return FLAMETHROWER_HOLD;
        }
    }

    // 20 / ATTACK_SPEED ticks between damage applications (8 at the flamethrower's own 2.5).
    private static int damageIntervalTicks(LivingEntity entity) {
        double speed = com.YqIl1.yqils_arknights.util.SkillAttackSpeed.of(entity); // capped at 4.0
        return Math.max(1, (int) Math.round(20.0D / speed));
    }
}
