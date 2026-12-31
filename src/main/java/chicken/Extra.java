package chicken;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.function.Predicate;

/** The extra modules. */
final class Extra {
    private static boolean reaching, eating, wasOnGround;
    private static int restoreSlot = -1, eatSlot = -1, delay;

    private Extra() {}

    static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!level.isClientSide() || player != mc.player || !Chicken.allowed()) return InteractionResult.PASS;
            LocalPlayer p = mc.player;

            int weapon = -1;
            if (Chicken.on("Shield Breaker") && entity instanceof LivingEntity t && t.isBlocking())
                weapon = find(p, s -> s.is(ItemTags.AXES));
            if (weapon < 0 && Chicken.on("Mace Swap")) weapon = find(p, s -> s.is(Items.MACE));
            if (weapon < 0 && Chicken.on("Spear Swap"))
                weapon = find(p, s -> s.getItem().getDescriptionId().endsWith("_spear"));
            if (weapon >= 0 && weapon != p.getInventory().getSelectedSlot()) {
                restoreSlot = p.getInventory().getSelectedSlot();
                p.getInventory().setSelectedSlot(weapon);
            }

            if (Chicken.on("Criticals") && p.onGround() && entity instanceof LivingEntity) {
                p.connection.send(new ServerboundMovePlayerPacket.Pos(
                        p.getX(), p.getY() + 0.0625, p.getZ(), false, p.horizontalCollision));
                p.connection.send(new ServerboundMovePlayerPacket.Pos(
                        p.getX(), p.getY(), p.getZ(), false, p.horizontalCollision));
            }
            return InteractionResult.PASS;
        });
    }

    /** First hotbar slot that matches, or -1. */
    private static int find(LocalPlayer p, Predicate<ItemStack> test) {
        for (int i = 0; i < 9; i++) if (test.test(p.getInventory().getItem(i))) return i;
        return -1;
    }

    private static boolean replaceable(Minecraft mc, BlockPos pos) {
        return mc.level.getBlockState(pos).canBeReplaced();
    }

    static void tick(Minecraft mc, LocalPlayer p) {
        if (restoreSlot >= 0) {
            p.getInventory().setSelectedSlot(restoreSlot);
            restoreSlot = -1;
        }
        if (delay > 0) delay--;
        boolean noScreen = mc.gui.screen() == null;

        boolean reach = Chicken.on("Reach");
        if (reach || reaching) {
            p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(reach ? Settings.get("Reach") : 3.0);
            reaching = reach;
        }

        if (Chicken.on("Aim Assist") && noScreen) aim(mc, p);

        if (Chicken.on("Auto Doublehand") && p.getHealth() <= 8) {
            int totem = find(p, s -> s.is(Items.TOTEM_OF_UNDYING));
            if (totem >= 0) p.getInventory().setSelectedSlot(totem);
        }

        gapple(mc, p, noScreen);

        // One-shot: turning it on swaps once, then switches itself off.
        if (Chicken.ENABLED.remove("Elytra Swap")) {
            int slot = find(p, s -> s.is(Items.ELYTRA));
            if (slot >= 0) {
                restoreSlot = p.getInventory().getSelectedSlot();
                p.getInventory().setSelectedSlot(slot);
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            }
        }

        if (Chicken.on("No Hit Delay")) clearHitDelay(mc);
        if (Chicken.on("Hover Totem")) hoverTotem(mc, p);

        if (Chicken.on("No Slow") && p.isUsingItem() && p.onGround()) {
            Vec3 v = p.getDeltaMovement();
            Vec3 move = input(mc, p).scale(0.2);
            if (move.x != 0 || move.z != 0) p.setDeltaMovement(move.x, v.y, move.z);
        }

        if (noScreen && delay == 0) {
            if (Chicken.on("Auto Hit Crystal")) hitCrystal(mc, p);
            if (Chicken.on("Mace Bomber")) maceBomb(mc, p);
            if (Chicken.on("Auto Crystal")) crystal(mc, p);
            if (Chicken.on("Anchor Macro")) anchor(mc, p);
        }

        if (Chicken.on("Elytra Fly") && p.isFallFlying()) {
            Vec3 look = p.getLookAngle();
            p.setDeltaMovement(mc.options.keyUp.isDown() ? look.scale(Settings.get("Elytra Speed")) : new Vec3(0, -0.02, 0));
        }

        if (Chicken.on("Scaffold") && noScreen) scaffold(mc, p);

        if (Chicken.on("Safe Walk") && p.onGround() && !mc.options.keyJump.isDown()) {
            Vec3 v = p.getDeltaMovement();
            BlockPos ahead = BlockPos.containing(p.getX() + v.x * 3, p.getY() - 0.5, p.getZ() + v.z * 3);
            if (replaceable(mc, ahead) && replaceable(mc, ahead.below())) p.setDeltaMovement(0, v.y, 0);
        }

        if (Chicken.on("Velocity") && p.hurtTime >= 9) {
            Vec3 v = p.getDeltaMovement();
            double keep = Settings.get("Knockback");
            p.setDeltaMovement(v.x * keep, v.y, v.z * keep);
        }

        if (Chicken.on("Long Jump") && wasOnGround && !p.onGround() && mc.options.keyJump.isDown()) {
            Vec3 v = p.getDeltaMovement();
            double boost = Settings.get("Long Jump");
            p.setDeltaMovement(v.x * boost, v.y, v.z * boost);
        }
        wasOnGround = p.onGround();

        if (Chicken.on("Inventory Move") && mc.gui.screen() instanceof AbstractContainerScreen<?>)
            KeyMapping.setAll();
    }

    private static void aim(Minecraft mc, LocalPlayer p) {
        Player best = null;
        for (Player other : mc.level.players()) {
            if (other != p && other.isAlive() && !other.isSpectator() && p.distanceTo(other) < 4.5
                    && p.hasLineOfSight(other) && (best == null || p.distanceTo(other) < p.distanceTo(best)))
                best = other;
        }
        if (best == null) return;
        Vec3 d = best.getEyePosition().subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        float turn = ((yaw - p.getYRot()) % 360 + 540) % 360 - 180;
        if (Math.abs(turn) > 60) return;
        p.setYRot(p.getYRot() + turn * (float) Settings.get("Aim Strength"));
        p.setXRot(p.getXRot() + (pitch - p.getXRot()) * (float) Settings.get("Aim Strength"));
    }

    private static void gapple(Minecraft mc, LocalPlayer p, boolean noScreen) {
        boolean want = Chicken.on("Auto Gapple") && noScreen && p.getHealth() <= Settings.get("Gapple Health");
        int slot = find(p, s -> s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE));
        if (want && slot >= 0) {
            if (!eating) eatSlot = p.getInventory().getSelectedSlot();
            eating = true;
            p.getInventory().setSelectedSlot(slot);
            mc.options.keyUse.setDown(true);
        } else if (eating) {
            eating = false;
            mc.options.keyUse.setDown(false);
            p.getInventory().setSelectedSlot(eatSlot);
        }
    }

    private static void crystal(Minecraft mc, LocalPlayer p) {
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystal crystal) {
            mc.gameMode.attack(p, crystal);
            p.swing(InteractionHand.MAIN_HAND);
            if (Chicken.on("Crystal Optimizer")) crystal.discard();
            delay = 2;
        } else if (mc.options.keyUse.isDown() && p.getMainHandItem().is(Items.END_CRYSTAL)
                && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK)) {
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
                p.swing(InteractionHand.MAIN_HAND);
                delay = 2;
            }
        }
    }

    /** Hold use while looking at an anchor: charges it, then sets it off. */
    private static void anchor(Minecraft mc, LocalPlayer p) {
        if (!mc.options.keyUse.isDown() || !(mc.hitResult instanceof BlockHitResult hit)) return;
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        if (!state.is(Blocks.RESPAWN_ANCHOR)) return;
        boolean empty = state.getValue(RespawnAnchorBlock.CHARGE) == 0;
        int slot = find(p, s -> empty == s.is(Items.GLOWSTONE));
        if (slot < 0) return;
        boolean detonating = !empty;
        p.getInventory().setSelectedSlot(slot);
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
        p.swing(InteractionHand.MAIN_HAND);
        delay = 3;

        // Double Anchor: put the next anchor straight into the same spot.
        if (detonating && Chicken.on("Double Anchor")) {
            int next = find(p, s -> s.is(Items.RESPAWN_ANCHOR));
            if (next < 0) return;
            p.getInventory().setSelectedSlot(next);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
        }
    }

    /** Where the movement keys point, as a flat direction of length 1 (or 0). */
    static Vec3 input(Minecraft mc, LocalPlayer p) {
        double forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        double left = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        double yaw = Math.toRadians(p.getYRot());
        double x = -Math.sin(yaw) * forward + Math.cos(yaw) * left;
        double z = Math.cos(yaw) * forward + Math.sin(yaw) * left;
        double length = Math.hypot(x, z);
        return length == 0 ? Vec3.ZERO : new Vec3(x / length, 0, z / length);
    }

    /** Hold attack on obsidian or bedrock: places a crystal, then breaks it. */
    private static void hitCrystal(Minecraft mc, LocalPlayer p) {
        if (!mc.options.keyAttack.isDown()) return;
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EndCrystal crystal) {
            mc.gameMode.attack(p, crystal);
            p.swing(InteractionHand.MAIN_HAND);
            delay = 2;
        } else if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            int slot = find(p, s -> s.is(Items.END_CRYSTAL));
            if (slot < 0 || !(state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK))) return;
            p.getInventory().setSelectedSlot(slot);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
            delay = 2;
        }
    }

    /** While falling onto a target: switch to the mace and hit. */
    private static void maceBomb(Minecraft mc, LocalPlayer p) {
        if (p.fallDistance < 3 || !(mc.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()) return;
        int mace = find(p, s -> s.is(Items.MACE));
        if (mace < 0) return;
        p.getInventory().setSelectedSlot(mace);
        mc.gameMode.attack(p, target);
        p.swing(InteractionHand.MAIN_HAND);
        delay = 10;
    }

    private static void clearHitDelay(Minecraft mc) {
        try {
            var field = Minecraft.class.getDeclaredField("missTime");
            field.setAccessible(true);
            field.setInt(mc, 0);
        } catch (ReflectiveOperationException e) {
            Chicken.ENABLED.remove("No Hit Delay");
        }
    }

    /** With your inventory open, pointing at a totem moves it to your offhand. */
    private static void hoverTotem(Minecraft mc, LocalPlayer p) {
        if (!(mc.gui.screen() instanceof InventoryScreen screen)
                || p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        try {
            var field = AbstractContainerScreen.class.getDeclaredField("hoveredSlot");
            field.setAccessible(true);
            if (field.get(screen) instanceof Slot slot && slot.getItem().is(Items.TOTEM_OF_UNDYING))
                mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, slot.index, 40, ContainerInput.SWAP, p);
        } catch (ReflectiveOperationException e) {
            Chicken.ENABLED.remove("Hover Totem");
        }
    }

    private static void scaffold(Minecraft mc, LocalPlayer p) {
        BlockPos pos = BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ());
        if (!replaceable(mc, pos)) return;
        int slot = find(p, s -> s.getItem() instanceof BlockItem);
        if (slot < 0) return;
        for (Direction side : Direction.values()) {
            BlockPos against = pos.relative(side);
            if (replaceable(mc, against)) continue;
            int previous = p.getInventory().getSelectedSlot();
            p.getInventory().setSelectedSlot(slot);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(
                    Vec3.atCenterOf(against), side.getOpposite(), against, false));
            p.swing(InteractionHand.MAIN_HAND);
            p.getInventory().setSelectedSlot(previous);
            return;
        }
    }
}
