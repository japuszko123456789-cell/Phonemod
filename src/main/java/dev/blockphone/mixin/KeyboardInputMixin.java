package dev.blockphone.mixin;

import dev.blockphone.Phone;
import dev.blockphone.ui.PhoneScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While you are zoomed into the phone, keys play the game and your player stands still. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void blockphone$still(CallbackInfo info) {
        if (Minecraft.getInstance().screen instanceof PhoneScreen) {
            keyPresses = Input.EMPTY;
            moveVector = Vec2.ZERO;
        } else if (Phone.swiping() && keyPresses.jump() && !keyPresses.shift()) {
            // The press is a swipe on the phone, not a jump.
            keyPresses = new Input(keyPresses.forward(), keyPresses.backward(), keyPresses.left(), keyPresses.right(),
                    false, false, keyPresses.sprint());
        }
    }
}
