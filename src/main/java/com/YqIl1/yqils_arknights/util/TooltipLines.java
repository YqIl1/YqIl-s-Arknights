package com.YqIl1.yqils_arknights.util;

import net.minecraft.network.chat.Component;

import java.util.List;

// Item tooltips don't break lines on "\n" (it draws as a box), so a lang description with several lines is
// resolved to text and added one tooltip line per "\n". Args (e.g. the skill-key keybind) are filled in first;
// tooltips are only built on the client, where keybinds resolve to the player's current key.
public final class TooltipLines {
    private TooltipLines() {
    }

    public static void add(List<Component> tooltip, String key, Object... args) {
        addStyled(tooltip, null, key, args);
    }

    // Same, with a colour/format on every line (e.g. ChatFormatting.GRAY for flavour text).
    public static void addStyled(List<Component> tooltip, @org.jetbrains.annotations.Nullable net.minecraft.ChatFormatting format,
                                 String key, Object... args) {
        String text = Component.translatable(key, args).getString();
        for (String line : text.split("\n", -1)) {
            net.minecraft.network.chat.MutableComponent c = Component.literal(line);
            tooltip.add(format != null ? c.withStyle(format) : c);
        }
    }
}
