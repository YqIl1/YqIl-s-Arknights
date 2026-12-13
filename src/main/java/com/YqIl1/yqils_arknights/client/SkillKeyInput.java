package com.YqIl1.yqils_arknights.client;

import com.YqIl1.yqils_arknights.Yqils_arknights;
import com.YqIl1.yqils_arknights.item.custom.ActivatableSkillItem;
import com.YqIl1.yqils_arknights.network.ModNetwork;
import com.YqIl1.yqils_arknights.network.SkillKeyPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

// The skill key (default R, rebindable in Options -> Controls -> Key Binds): activates the skill of the
// ActivatableSkillItem in the main hand (or off hand). Replaces every weapon's old trigger (right click,
// shift + right click, hold right click, Typhon's shift + left click). PRTS keeps right click for its wheel.
// While stunned, StunInput drains this key at the start of the tick, and the server refuses it too.
public final class SkillKeyInput {
    public static final KeyMapping ACTIVATE_SKILL = new KeyMapping(
            ActivatableSkillItem.SKILL_KEY_NAME, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.yqils_arknights");

    private SkillKeyInput() {
    }

    @Mod.EventBusSubscriber(modid = Yqils_arknights.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(ACTIVATE_SKILL);
        }
    }

    @Mod.EventBusSubscriber(modid = Yqils_arknights.MODID, value = Dist.CLIENT)
    public static final class Handler {
        private Handler() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            while (ACTIVATE_SKILL.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    ModNetwork.CHANNEL.sendToServer(new SkillKeyPacket());
                }
            }
        }
    }
}
