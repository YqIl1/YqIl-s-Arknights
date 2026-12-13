package com.YqIl1.yqils_arknights.network;

import com.YqIl1.yqils_arknights.effect.ModEffects;
import com.YqIl1.yqils_arknights.item.custom.ActivatableSkillItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

// Client -> server: the player pressed the skill key (default R, see client/SkillKeyInput).
// Carries no data; the server picks the weapon itself: main hand first, then off hand (e.g. Nearl's shield),
// and does all cooldown / readiness checks through the item's onSkillKey.
public class SkillKeyPacket {
    public static void encode(SkillKeyPacket msg, FriendlyByteBuf buf) {
    }

    public static SkillKeyPacket decode(FriendlyByteBuf buf) {
        return new SkillKeyPacket();
    }

    public static void handle(SkillKeyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && !player.isSpectator() && !player.hasEffect(com.YqIl1.yqils_arknights.util.BabelEffects.STUN.get())) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.getItem() instanceof ActivatableSkillItem skillItem) {
                    skillItem.onSkillKey(stack, player.serverLevel(), player);
                    player.swing(hand, true);
                    break;
                }
            }
        }
        ctx.get().setPacketHandled(true);
    }
}
