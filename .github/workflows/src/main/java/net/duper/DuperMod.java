package net.duper;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

public class DuperMod implements ClientModInitializer {

    private static ClickSlotC2SPacket last;
    private static boolean replaying = false;
    private static int pending = 0, idx = 0, gap = 0, guardAt = -1;
    private static Item guardItem = null;

    public static int count = 1;
    public static int spacing = 1;
    public static boolean bump = true;
    public static boolean guard = true;

    private static final Map<Integer, Boolean> DOWN = new HashMap<>();

    public static void capture(ClickSlotC2SPacket packet) {
        if (!replaying) last = packet;
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden) return;
            String state = pending > 0 ? "RUNNING" : (last == null ? "no capture" : "ready");
            ctx.drawText(mc.textRenderer, Text.literal(
                    "duper x" + count + " gap:" + spacing + "t " + (bump ? "bump" : "raw") + " " + state),
                    6, 6, 0xFF55FF55, true);
        });
    }

    private static boolean pressed(MinecraftClient mc, int key) {
        boolean now = InputUtil.isKeyPressed(mc.getWindow().getHandle(), key);
        boolean before = DOWN.getOrDefault(key, false);
        DOWN.put(key, now);
        return now && !before;
    }

    private void tick(MinecraftClient mc) {
        if (mc.player == null || mc.getNetworkHandler() == null) { pending = 0; return; }

        if (pressed(mc, GLFW.GLFW_KEY_RIGHT_BRACKET)) count = Math.min(count + 1, 64);
        if (pressed(mc, GLFW.GLFW_KEY_LEFT_BRACKET))  count = Math.max(count - 1, 1);
        if (pressed(mc, GLFW.GLFW_KEY_EQUAL))         spacing = Math.min(spacing + 1, 10);
        if (pressed(mc, GLFW.GLFW_KEY_MINUS))         spacing = Math.max(spacing - 1, 0);

        if (pressed(mc, GLFW.GLFW_KEY_V)
                && last != null && pending == 0 && mc.currentScreen != null) {
            pending = count;
            idx = 0;
            gap = 0;
            guardItem = last.getStack().getItem();
        }

        if (pending > 0 && last != null && gap-- <= 0) {
            send(mc, last, idx + 1);
            pending--;
            idx++;
            gap = spacing;
            if (pending == 0) guardAt = 12;
        }

        if (guardAt > 0 && --guardAt == 0 && guard) grab(mc);
    }

    private void send(MinecraftClient mc, ClickSlotC2SPacket p, int delta) {
        ClickSlotC2SPacket out = bump
                ? new ClickSlotC2SPacket(p.getSyncId(), p.getRevision() + delta, p.getSlot(),
                    p.getButton(), p.getActionType(), p.getStack(), p.getModifiedSlots())
                : p;
        replaying = true;
        try {
            mc.getNetworkHandler().sendPacket(out);
        } finally {
            replaying = false;
        }
    }

    private void grab(MinecraftClient mc) {
        if (guardItem == null || mc.player.currentScreenHandler == null) return;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory == mc.player.getInventory() && slot.getStack().isOf(guardItem)) {
                ClickSlotC2SPacket grabPacket = new ClickSlotC2SPacket(
                        mc.player.currentScreenHandler.syncId,
                        mc.player.currentScreenHandler.getRevision() + 1,
                        slot.id, 0, SlotActionType.PICKUP,
                        mc.player.currentScreenHandler.getCursorStack(),
                        Int2ObjectMaps.emptyMap());
                replaying = true;
                try {
                    mc.getNetworkHandler().sendPacket(grabPacket);
                } finally {
                    replaying = false;
                }
                return;
            }
        }
    }
}
