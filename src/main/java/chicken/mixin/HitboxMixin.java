package chicken.mixin;

import chicken.Chicken;
import chicken.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class HitboxMixin {
    @Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true, require = 0)
    private void chicken$hitbox(CallbackInfoReturnable<Float> cir) {
        Object self = this;
        if (self instanceof Player && self != Minecraft.getInstance().player
                && Chicken.on("Hitbox") && Chicken.allowed()) {
            cir.setReturnValue((float) Settings.get("Hitbox Size"));
        }
    }
}
