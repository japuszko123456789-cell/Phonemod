package dev.blockphone.mixin;

import dev.blockphone.Alarms;
import dev.blockphone.BlockPhone;
import dev.blockphone.Browser;
import dev.blockphone.Phone;
import dev.blockphone.Shutter;
import net.minecraft.client.KeyMapping;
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
        if (player == null || player.isSpectator()) return;
        Minecraft mc = (Minecraft) (Object) this;
        while (BlockPhone.HEADPHONES.consumeClick()) Phone.toggleHeadphones(mc);
        boolean flip = blockphone$pressed(BlockPhone.FLIP_CAMERA);
        if (Alarms.ringing() != null && blockphone$pressed(options.keySwapOffhand)) Alarms.stop();
        if (!Phone.out()) {
            // Sneak + F still swaps your real items.
            if (!options.keyShift.isDown() && blockphone$pressed(options.keySwapOffhand)) Phone.take(mc);
            return;
        }
        boolean away = blockphone$pressed(options.keySwapOffhand);
        boolean hands = blockphone$pressed(BlockPhone.OFFHAND);
        boolean zoom = blockphone$pressed(BlockPhone.ZOOM);
        int swipes = 0;
        while (options.keyJump.consumeClick()) swipes++;
        if (hands) Phone.switchHands(mc);
        if (Phone.offhand()) {
            // The phone is in one hand: every other key still works the game.
            if (away) Phone.putAway(mc);
            else if (zoom) Phone.zoom(mc);
            if (swipes > 0 && Phone.swiping() && !options.keyShift.isDown()) Browser.swipe();
            return;
        }
        // Both hands are on the phone, so these keys belong to it.
        boolean left = blockphone$pressed(options.keyAttack);
        boolean right = blockphone$pressed(options.keyUse);
        blockphone$pressed(options.keyDrop);
        blockphone$pressed(options.keyInventory);
        blockphone$pressed(options.keyPickItem);
        for (KeyMapping slot : options.keyHotbarSlots) blockphone$pressed(slot);

        if (Phone.stage() == Phone.Stage.CAMERA) {
            if (away || right) Phone.closeCamera(mc);
            else {
                if (flip) Phone.flipCamera(mc);
                if (left) Shutter.shoot();
            }
        } else if (away) {
            Phone.putAway(mc);
        } else if (left) {
            if (Phone.stage() == Phone.Stage.LOCKED) Phone.unlock();
            else Phone.zoom(mc);
        }
    }

    private static boolean blockphone$pressed(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void blockphone$use(CallbackInfo info) {
        if (Phone.busy()) info.cancel();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void blockphone$attack(CallbackInfoReturnable<Boolean> info) {
        if (Phone.busy()) info.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void blockphone$mine(boolean down, CallbackInfo info) {
        if (Phone.busy()) info.cancel();
    }
}
