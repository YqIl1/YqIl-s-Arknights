package com.YqIl1.yqils_arknights.util;

import com.susen36.babel.api.elemental.ElementType;
import com.susen36.babel.elemental.base.EPManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

// Babel elemental injury (元素损伤) helpers. Babel only takes whole points, while our amounts are fractions of ATK
// (e.g. 8% of 4 ATK = 0.32), so the fractional part is carried over per target and type in its persistent data
// and applied once it adds up to a whole point. Server side only.
public final class BabelElemental {
    private static final String REMAINDER_KEY = "yqils_arknights:ep_remainder_";

    private BabelElemental() {
    }

    // 灼燃损伤
    public static void burn(LivingEntity target, @Nullable LivingEntity attacker, float amount) {
        hurt(target, ElementType.BURN, attacker, amount);
    }

    public static void hurt(LivingEntity target, ElementType type, @Nullable LivingEntity attacker, float amount) {
        if (target.level().isClientSide || amount <= 0) return;
        CompoundTag data = target.getPersistentData();
        String key = REMAINDER_KEY + type.name().toLowerCase(java.util.Locale.ROOT);
        float total = data.getFloat(key) + amount;
        int whole = (int) Math.floor(total);
        data.putFloat(key, total - whole);
        if (whole > 0) {
            EPManager.hurtElemental(target, type, attacker, whole);
        }
    }
}
