package chicken.mixin;

import chicken.Chicken;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class GlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void chicken$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!Chicken.allowed()) return;
        String type = entity.getType().getDescriptionId();
        if (type.endsWith(".villager") && Chicken.on("Villager ESP")
                || type.endsWith(".end_crystal") && Chicken.on("Crystal ESP")
                || entity instanceof ItemEntity elytra && elytra.getItem().is(Items.ELYTRA) && Chicken.on("Elytra ESP")
                || entity instanceof ItemEntity totem && totem.getItem().is(Items.TOTEM_OF_UNDYING) && Chicken.on("Totem ESP")
                || entity instanceof Player && Chicken.on("Player ESP")
                || entity instanceof Mob && Chicken.on("Mob ESP")
                || entity instanceof ItemEntity && Chicken.on("Item ESP")) {
            cir.setReturnValue(true);
        }
    }
}
