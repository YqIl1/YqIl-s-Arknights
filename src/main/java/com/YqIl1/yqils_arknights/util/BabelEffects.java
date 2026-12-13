package com.YqIl1.yqils_arknights.util;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

// Babel's status effects that this mod uses as its own Stun and Silence. Referenced by registry name (stable)
// rather than Babel's internal init classes. All of our extra Stun / Silence behaviour is attached to these
// effects through events in ModEventHandlers (and client/StunInput) -- so it also applies when Babel itself or
// another Babel-based mod applies them.
public final class BabelEffects {
    public static final RegistryObject<MobEffect> STUN =
            RegistryObject.create(new ResourceLocation("babel", "stun"), ForgeRegistries.MOB_EFFECTS);
    public static final RegistryObject<MobEffect> SILENCE =
            RegistryObject.create(new ResourceLocation("babel", "silenced"), ForgeRegistries.MOB_EFFECTS);

    private BabelEffects() {
    }
}
