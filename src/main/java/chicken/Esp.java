package chicken;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Boxes, tracers and nametags, drawn through walls. */
final class Esp {
    private record Box(BlockPos pos, int color) {}

    private static final List<Box> BOXES = new ArrayList<>();
    private static Block chosen;
    private static int timer;

    private Esp() {}

    static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> draw(Minecraft.getInstance()));
    }

    /** "block.minecraft.oak_planks" becomes "oak_planks". */
    private static String id(Block block) {
        String key = block.getDescriptionId();
        return key.substring(key.lastIndexOf('.') + 1);
    }

    /** Colour for a block with a block entity, or 0 to skip it. */
    private static int containerColor(String id) {
        boolean shulker = id.endsWith("shulker_box");
        if (Chicken.on("Spawner ESP") && id.endsWith("spawner")) return 0xFFFF3030;
        if (Chicken.on("Ender Chest ESP") && id.equals("ender_chest")) return 0xFFB040FF;
        if (Chicken.on("Chest ESP") && (id.endsWith("chest") && !id.equals("ender_chest"))) return 0xFFFFA020;
        if (Chicken.on("Shulker ESP") && shulker) return 0xFFFF60C0;
        if (Chicken.on("Hopper ESP") && id.equals("hopper")) return 0xFFA0A0A0;
        if (Chicken.on("Furnace ESP") && (id.endsWith("furnace") || id.equals("smoker"))) return 0xFFC0C0C0;
        if (Chicken.on("Beacon ESP") && id.equals("beacon")) return 0xFF40FFFF;
        if (Chicken.on("Bed ESP") && id.endsWith("_bed")) return 0xFFFF8080;
        if (Chicken.on("Storage ESP") && (shulker || id.endsWith("chest") || id.equals("barrel")
                || id.equals("hopper") || id.equals("dispenser") || id.equals("dropper"))) return 0xFF40FF40;
        return 0;
    }

    /** Colour for an ordinary block, or 0 to skip it. */
    private static int blockColor(Minecraft mc, BlockPos pos, Block block) {
        String id = id(block);
        if (Chicken.on("Ancient Debris ESP") && id.equals("ancient_debris")) return 0xFFB06040;
        if ((Chicken.on("Ores ESP") || Chicken.on("X-Ray"))
                && (id.endsWith("_ore") || id.equals("ancient_debris"))) {
            if (id.contains("diamond")) return 0xFF40E0FF;
            if (id.contains("emerald")) return 0xFF30FF60;
            if (id.contains("gold")) return 0xFFFFD020;
            if (id.contains("redstone")) return 0xFFFF2020;
            if (id.contains("lapis")) return 0xFF3060FF;
            return 0xFFE0E0E0;
        }
        if (Chicken.on("Portal ESP") && (id.equals("nether_portal") || id.startsWith("end_portal"))) return 0xFFA020F0;
        if (Chicken.on("Block ESP") && block == chosen) return 0xFFFFFF40;
        if (Chicken.on("Hole ESP") && isHole(mc, pos)) return 0xFF20FF90;
        return 0;
    }

    /** A 1x1 space you can stand in with blast-proof blocks below and around it. */
    private static boolean isHole(Minecraft mc, BlockPos pos) {
        if (!mc.level.getBlockState(pos).isAir() || !mc.level.getBlockState(pos.above()).isAir()) return false;
        for (Direction d : Direction.values()) {
            if (d == Direction.UP) continue;
            Block b = mc.level.getBlockState(pos.relative(d)).getBlock();
            if (b != Blocks.BEDROCK && b != Blocks.OBSIDIAN) return false;
        }
        return true;
    }

    /** Rescans the world once a second. */
    static void tick(Minecraft mc, LocalPlayer p) {
        if (!Chicken.on("Block ESP")) chosen = null;
        else if (chosen == null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
            chosen = mc.level.getBlockState(hit.getBlockPos()).getBlock();

        if (timer-- > 0) return;
        timer = 20;
        BOXES.clear();

        int cx = p.getBlockX() >> 4, cz = p.getBlockZ() >> 4;
        for (int x = cx - 6; x <= cx + 6; x++) {
            for (int z = cz - 6; z <= cz + 6; z++) {
                if (!mc.level.hasChunk(x, z)) continue;
                for (BlockEntity be : mc.level.getChunk(x, z).getBlockEntities().values()) {
                    int color = containerColor(id(be.getBlockState().getBlock()));
                    if (color != 0) BOXES.add(new Box(be.getBlockPos(), color));
                }
            }
        }

        if (!(Chicken.on("Ores ESP") || Chicken.on("X-Ray") || Chicken.on("Ancient Debris ESP")
                || Chicken.on("Portal ESP") || Chicken.on("Block ESP") || Chicken.on("Hole ESP"))) return;
        int r = (int) Settings.get("ESP Range");
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-r, -r, -r), p.blockPosition().offset(r, r, r))) {
            var state = mc.level.getBlockState(pos);
            if (state.isAir() && !Chicken.on("Hole ESP")) continue;
            int color = blockColor(mc, pos, state.getBlock());
            if (color != 0) BOXES.add(new Box(pos.immutable(), color));
            if (BOXES.size() >= 3000) break;
        }
    }

    private static void draw(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !Chicken.allowed()) return;

        for (Box box : BOXES)
            Gizmos.cuboid(box.pos(), GizmoStyle.stroke(box.color(), 2f)).setAlwaysOnTop();

        boolean tracers = Chicken.on("Tracers"), tags = Chicken.on("Nametags");
        if (!tracers && !tags) return;
        Vec3 start = p.getEyePosition().add(p.getLookAngle());
        for (Player other : mc.level.players()) {
            if (other == p) continue;
            Entity e = other;
            Vec3 at = new Vec3(e.getX(), e.getY(), e.getZ());
            if (tracers) Gizmos.line(start, at.add(0, 1, 0), 0xFFFF4040).setAlwaysOnTop();
            if (tags) Gizmos.billboardText(other.getName().getString() + " " + Math.round(other.getHealth()),
                    at.add(0, 2.4, 0), TextGizmo.Style.whiteAndCentered()).setAlwaysOnTop();
        }
    }
}
