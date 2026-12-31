package chicken;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import java.util.HashSet;
import java.util.Set;

public class Chicken implements ClientModInitializer {
    /** Modules that have working code. The rest show greyed out. */
    public static final Set<String> READY = Set.of("Auto Totem", "Trigger Bot", "Auto Sprint",
            "Auto Walk", "No Fall", "Spider", "Player ESP", "Mob ESP", "Item ESP",
            "Fly", "Speed", "Step", "Jesus", "High Jump", "Auto Jump Reset",
            "Villager ESP", "Crystal ESP", "Elytra ESP", "Totem ESP");
    public static final Set<String> ENABLED = new HashSet<>();
    private boolean walking, stepping, wasOnGround;

    public static boolean on(String name) { return ENABLED.contains(name); }

    /** Only singleplayer and 2b2t. */
    public static boolean allowed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hasSingleplayerServer()) return true;
        if (mc.getCurrentServer() == null) return false;
        String host = mc.getCurrentServer().ip.toLowerCase().split(":")[0];
        return host.equals("2b2t.org") || host.equals("connect.2b2t.org");
    }

    @Override
    public void onInitializeClient() {
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.chickenclient.menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) mc.setScreenAndShow(new Menu());
            tick(mc);
        });
    }

    private void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        boolean active = p != null && mc.gameMode != null && allowed();

        if (active && on("Auto Walk")) {
            mc.options.keyUp.setDown(true);
            walking = true;
        } else if (walking) {
            mc.options.keyUp.setDown(false);
            walking = false;
        }
        if (!active) return;

        if (on("Auto Sprint") && mc.options.keyUp.isDown() && !p.horizontalCollision) p.setSprinting(true);

        if (on("No Fall") && p.fallDistance > 2 && !p.isFallFlying())
            p.connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, p.horizontalCollision));

        if (on("Spider") && p.horizontalCollision) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.2, v.z);
        }

        boolean step = on("Step");
        if (step || stepping) {
            p.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(step ? 1.0 : 0.6);
            stepping = step;
        }

        if (on("Fly")) {
            Vec3 v = p.getDeltaMovement();
            double y = mc.options.keyJump.isDown() ? 0.4 : mc.options.keyShift.isDown() ? -0.4 : 0;
            p.setDeltaMovement(v.x, y, v.z);
        }

        if (on("Speed") && p.onGround()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 1.3, v.y, v.z * 1.3);
        }

        if (on("Jesus") && (p.isInWater() || p.isInLava()) && !mc.options.keyShift.isDown()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.1, v.z);
        }

        if (on("High Jump") && wasOnGround && !p.onGround() && mc.options.keyJump.isDown()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, 0.7, v.z);
        }
        wasOnGround = p.onGround();

        if (on("Auto Jump Reset") && p.hurtTime == 9 && p.onGround()) p.jumpFromGround();

        if (on("Auto Totem") && p.containerMenu == p.inventoryMenu
                && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            for (int i = 0; i < 36; i++) {
                if (p.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                    int slot = i < 9 ? i + 36 : i;
                    mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, p);
                    break;
                }
            }
        }

        if (on("Trigger Bot") && mc.gui.screen() == null && p.getAttackStrengthScale(0) >= 1
                && mc.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target && target.isAlive()) {
            mc.gameMode.attack(p, target);
            p.swing(InteractionHand.MAIN_HAND);
        }
    }
}
