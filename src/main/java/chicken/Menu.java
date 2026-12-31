package chicken;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

public class Menu extends Screen {
    private static final String[] TABS = {"PVP", "ESP", "Movement"};
    private static final String[][] MODS = {
        ("Aim Assist,Anchor Macro,Auto Crystal,Auto Doublehand,Auto Hit Crystal,Auto Jump Reset,Auto Totem,"
            + "Crystal Optimizer,Double Anchor,Elytra Swap,Hitbox,Hover Totem,Mace Bomber,Mace Swap,No Hit Delay,"
            + "Shield Breaker,Spear Swap,Trigger Bot,Reach,Auto Gapple,Criticals").split(","),
        ("Spawner ESP,Item ESP,Mob ESP,Storage ESP,Ores ESP,Ancient Debris ESP,X-Ray,Player ESP,Portal ESP,"
            + "Hole ESP,Block ESP,Shulker ESP,Tracers,Nametags,Chest ESP,Ender Chest ESP,Hopper ESP,Furnace ESP,"
            + "Beacon ESP,Villager ESP,Elytra ESP,Crystal ESP,Totem ESP,Bed ESP").split(","),
        ("Auto Sprint,Speed,Fly,Elytra Fly,No Fall,Step,Spider,Jesus,Scaffold,Safe Walk,No Slow,Velocity,"
            + "Long Jump,High Jump,Inventory Move,Auto Walk").split(",")
    };
    private static final int DARK = 0xFF2B2313, CREAM = 0xFFFDF8D6, YELLOW = 0xFFFFD93D, SAGE = 0xFF9BA983;
    private static int tab = 0;
    private EditBox search;

    public Menu() { super(Component.literal("Chicken Client")); }

    @Override
    protected void init() {
        search = new EditBox(font, width / 2 - 80, 32, 160, 18, Component.literal("Search..."));
        search.setHint(Component.literal("Search..."));
        addRenderableWidget(search);
    }

    private List<String> visible() {
        String q = search.getValue().toLowerCase();
        List<String> out = new ArrayList<>();
        for (int t = 0; t < MODS.length; t++)
            for (String m : MODS[t])
                if (q.isEmpty() ? t == tab : m.toLowerCase().contains(q)) out.add(m);
        return out;
    }

    private int cellW() { return Math.min(110, (width - 20) / 4); }
    private int left() { return (width - cellW() * 4) / 2; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, SAGE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        g.centeredText(font, "Chicken Client", width / 2, 14, 0xFFFFF3B0);
        if (!Chicken.allowed()) g.centeredText(font, "Disabled on this server", width / 2, height - 12, DARK);
        int tw = cellW() * 4 / 3;
        for (int t = 0; t < TABS.length; t++) {
            int x = left() + t * tw;
            g.fill(x, 56, x + tw - 4, 76, DARK);
            g.fill(x + 2, 58, x + tw - 6, 74, t == tab ? CREAM : YELLOW);
            g.text(font, TABS[t], x + (tw - 4 - font.width(TABS[t])) / 2, 62, DARK, false);
        }
        List<String> list = visible();
        for (int i = 0; i < list.size(); i++) {
            String m = list.get(i);
            int x = left() + (i % 4) * cellW(), y = 82 + (i / 4) * 18;
            g.fill(x, y, x + cellW(), y + 18, DARK);
            g.fill(x + 1, y + 1, x + cellW() - 1, y + 17, Chicken.on(m) ? YELLOW : CREAM);
            String label = font.plainSubstrByWidth(m, cellW() - 4);
            g.text(font, label, x + (cellW() - font.width(label)) / 2, y + 5,
                    Chicken.READY.contains(m) ? DARK : 0xFFAAA58C, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int tw = cellW() * 4 / 3;
        if (my >= 56 && my < 76 && mx >= left() && mx < left() + tw * 3) {
            tab = (int) (mx - left()) / tw;
            search.setValue("");
            return true;
        }
        if (my >= 82 && mx >= left() && mx < left() + cellW() * 4) {
            int i = (int) (my - 82) / 18 * 4 + (int) (mx - left()) / cellW();
            List<String> list = visible();
            if (i < list.size() && Chicken.READY.contains(list.get(i))) {
                String m = list.get(i);
                if (!Chicken.ENABLED.remove(m)) Chicken.ENABLED.add(m);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
