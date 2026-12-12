package net.duper.mixin;

import net.duper.DuperMod;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class PlayHandlerMixin {

    @Inject(method = "sendPacket", at = @At("HEAD"))
    private void duper$capture(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClickSlotC2SPacket click) {
            DuperMod.capture(click);
        }
    }
}
