package dev.blockphone.mixin;

import dev.blockphone.Phone;
import dev.blockphone.ui.RadialScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow @Final public Options options;
    @Shadow public LocalPlayer player;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void blockphone$keys(CallbackInfo info) {
        // Sneak + F still swaps your real items.
        if (player == null || player.isSpectator() || options.keyShift.isDown()) return;
        boolean pressed = false;
        while (options.keySwapOffhand.consumeClick()) pressed = true;
        if (pressed) {
            Minecraft mc = (Minecraft) (Object) this;
            mc.setScreen(RadialScreen.main(mc));
        }
        // Don't drop the real item hidden behind the phone.
        if (Phone.holding() == Phone.Holding.MAIN_HAND) {
            while (options.keyDrop.consumeClick()) { }
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void blockphone$rightClick(CallbackInfo info) {
        // Sneak + right click uses blocks and items as normal.
        if (player == null || Phone.holding() == Phone.Holding.AWAY || player.isShiftKeyDown()) return;
        info.cancel();
        Phone.open((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void blockphone$attack(CallbackInfoReturnable<Boolean> info) {
        if (Phone.holding() == Phone.Holding.MAIN_HAND) info.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void blockphone$mine(boolean down, CallbackInfo info) {
        if (Phone.holding() == Phone.Holding.MAIN_HAND) info.cancel();
    }
}
