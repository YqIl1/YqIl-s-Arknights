package com.YqIl1.yqils_arknights.attribute;

import com.YqIl1.yqils_arknights.Yqils_arknights;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

// Custom attributes. Registered in Yqils_arknights (ATTRIBUTES.register(modEventBus)).
@Mod.EventBusSubscriber(modid = Yqils_arknights.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, Yqils_arknights.MODID);

    // Skill point (SP) recovery speed of the player's skill weapons: SP per second = this value (base 1.0).
    // Anything can change it with ordinary attribute modifiers -- effects, gear, other mods, /attribute.
    // e.g. +0.5 ADDITION or +50% MULTIPLY_BASE -> 1.5 SP/s; 0 stops recovery. util/SkillPoints reads it.
    public static final RegistryObject<Attribute> SKILL_RECOVERY = ATTRIBUTES.register("skill_recovery",
            () -> new RangedAttribute("attribute.name.yqils_arknights.skill_recovery", 1.0D, 0.0D, 10.0D)
                    .setSyncable(true));

    private ModAttributes() {
    }

    @SubscribeEvent
    public static void onAttributeModification(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, SKILL_RECOVERY.get());
    }
}
