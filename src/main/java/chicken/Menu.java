package chicken;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Full-screen see-through menu: the world stays visible behind three glass panels. */
public class Menu extends Screen {
    private record Category(String name, int accent, List<String> modules) {}

    private static final List<Category> CATEGORIES = List.of(
            new Category("PVP", 0xFFFF5C6C, List.of("Aim Assist", "Anchor Macro", "Auto Crystal",
                    "Auto Doublehand", "Auto Hit Crystal", "Auto Jump Reset", "Auto Totem",
                    "Crystal Optimizer", "Double Anchor", "Elytra Swap", "Hitbox", "Hover Totem",
                    "Mace Bomber", "Mace Swap", "No Hit Delay", "Shield Breaker", "Spear Swap",
                    "Trigger Bot", "Reach", "Auto Gapple", "Criticals")),
            new Category("ESP", 0xFFFFD93D, List.of("Player ESP", "Mob ESP", "Item ESP", "Villager ESP",
                    "Crystal ESP", "Elytra ESP", "Totem ESP", "Spawner ESP",
                    "Storage ESP", "Ores ESP", "Ancient Debris ESP", "X-Ray",
                    "Portal ESP", "Hole ESP", "Block ESP", "Shulker ESP",
                    "Tracers", "Nametags", "Chest ESP", "Ender Chest ESP",
                    "Hopper ESP", "Furnace ESP", "Beacon ESP", "Bed ESP")),
            new Category("Movement", 0xFF4DD8FF, List.of("Auto Sprint", "Speed", "Fly", "Elytra Fly",
                    "No Fall", "Step", "Spider", "Jesus",
                    "Scaffold", "Safe Walk", "No Slow", "Velocity",
                    "Long Jump", "High Jump", "Inventory Move", "Auto Walk")));

    private static final int TOP = 58, HEADER = 22, GAP = 10;

    private static final float LOGO_SCALE = 0.09f;
    private static final int LOGO_WIDTH = 23; // 256 * LOGO_SCALE

    /** Chicken-and-egg pixel art as {x1, y1, x2, y2, color}. Later boxes paint over earlier ones. */
    private static final int[][] LOGO = {
            // egg shell
            {63, 220, 193, 242, 0x544E3C}, {41, 198, 215, 220, 0x544E3C},
            {19, 122, 41, 198, 0x756B4F}, {30, 111, 41, 122, 0x756B4F},
            {215, 133, 237, 198, 0x544E3C}, {215, 122, 226, 133, 0x544E3C},
            {41, 111, 215, 198, 0xB3A67C}, {63, 198, 85, 220, 0x8F845F},
            {85, 198, 171, 220, 0xB3A67C}, {171, 198, 193, 220, 0x8F845F},
            {193, 176, 215, 198, 0x8F845F}, {41, 111, 171, 155, 0xDDCE9B},
            {41, 155, 150, 176, 0xDDCE9B}, {63, 176, 128, 198, 0xDDCE9B},
            // chicken head
            {42, 0, 214, 111, 0xB27C0A}, {86, 0, 172, 82, 0xB68B25},
            {42, 41, 86, 82, 0x000000}, {173, 41, 214, 82, 0x000000},
            {0, 44, 42, 71, 0xE0870C}, {214, 44, 256, 71, 0xE0870C},
            {85, 82, 172, 108, 0x8A5A3A}, {85, 108, 116, 122, 0x5E3B1E},
            {128, 108, 161, 122, 0x5E3B1E}, {95, 122, 106, 133, 0x5E3B1E},
            {139, 122, 150, 133, 0x5E3B1E}, {42, 111, 73, 122, 0xB27C0A},
            {52, 122, 63, 133, 0xB27C0A}, {172, 111, 193, 122, 0xB27C0A},
            {182, 122, 193, 133, 0xB27C0A}};

    private final Map<String, Float> hover = new HashMap<>();
    private EditBox search;
    private String query = "";
    private Settings.Slider dragging;

    public Menu() {
        super(Component.literal("Chicken Client"));
    }

    @Override
    protected void init() {
        search = new EditBox(font, width / 2 - 80, 28, 160, 18, Component.literal("Search"));
        search.setHint(Component.literal("Search..."));
        search.setValue(query);
        search.setResponder(text -> query = text);
        addRenderableWidget(search);
        setInitialFocus(search);
    }

    private int panelWidth() {
        return Math.min(150, (width - GAP * 5) / 4);
    }

    private int panelX(int column) {
        int w = panelWidth();
        return (width - (w * 4 + GAP * 3)) / 2 + column * (w + GAP);
    }

    private int rowHeight() {
        int longest = CATEGORIES.stream().mapToInt(c -> c.modules().size()).max().orElse(1);
        return Mth.clamp((height - TOP - HEADER - 20) / longest, 10, 18);
    }

    private List<String> visible(Category category) {
        String q = query.toLowerCase();
        return category.modules().stream().filter(m -> m.toLowerCase().contains(q)).toList();
    }

    private void drawLogo(GuiGraphicsExtractor g, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(LOGO_SCALE, LOGO_SCALE);
        for (int[] b : LOGO) g.fill(b[0], b[1], b[2], b[3], 0xFF000000 | b[4]);
        g.pose().popMatrix();
    }

    /** No blur and no dirt: just a light tint over the whole screen. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x30000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        String title = "CHICKEN CLIENT";
        int half = font.width(title) / 2;
        g.centeredText(font, title, width / 2, 12, 0xFFFFD93D);
        drawLogo(g, width / 2 - half - LOGO_WIDTH - 6, 4);
        drawLogo(g, width / 2 + half + 6, 4);

        int w = panelWidth(), rowH = rowHeight();
        for (int c = 0; c < CATEGORIES.size(); c++) {
            Category category = CATEGORIES.get(c);
            List<String> modules = visible(category);
            int x = panelX(c);
            int bottom = TOP + HEADER + modules.size() * rowH + 4;

            g.fill(x, TOP, x + w, bottom, 0x90101014);
            g.fill(x, TOP, x + w, TOP + 2, category.accent());
            g.centeredText(font, category.name(), x + w / 2, TOP + 8, 0xFFFFFFFF);

            int y = TOP + HEADER;
            for (String module : modules) {
                boolean ready = Chicken.READY.contains(module);
                boolean enabled = Chicken.on(module);
                boolean over = ready && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + rowH;

                // Fades the highlight in and out as the mouse moves.
                float h = Mth.lerp(Math.min(1, delta * 0.6f), hover.getOrDefault(module, 0f), over ? 1f : 0f);
                hover.put(module, h);

                if (enabled) {
                    g.fill(x + 3, y, x + w - 3, y + rowH - 1, (category.accent() & 0x00FFFFFF) | 0x55000000);
                    g.fill(x + 3, y, x + 5, y + rowH - 1, category.accent());
                }
                if (h > 0.02f) g.fill(x + 3, y, x + w - 3, y + rowH - 1, (int) (h * 40) << 24 | 0xFFFFFF);

                int color = !ready ? 0xFF6E6E78 : enabled ? 0xFFFFFFFF : 0xFFCFCFD6;
                g.text(font, module, x + 10 + (int) (h * 3), y + (rowH - 8) / 2, color, true);
                y += rowH;
            }
        }
        drawSliders(g);
        if (!Chicken.allowed())
            g.centeredText(font, "Disabled on this server", width / 2, height - 12, 0xFFFF5C6C);
        super.extractRenderState(g, mouseX, mouseY, delta); // search box on top
    }

    private int sliderHeight() {
        return Mth.clamp((height - TOP - HEADER - 20) / Settings.ALL.size(), 17, 24);
    }

    private void drawSliders(GuiGraphicsExtractor g) {
        int x = panelX(3), w = panelWidth(), h = sliderHeight(), y = TOP + HEADER;
        g.fill(x, TOP, x + w, y + Settings.ALL.size() * h + 4, 0x90101014);
        g.fill(x, TOP, x + w, TOP + 2, 0xFF7CFF8A);
        g.centeredText(font, "Sliders", x + w / 2, TOP + 8, 0xFFFFFFFF);
        for (Settings.Slider s : Settings.ALL.values()) {
            String value = String.format("%.2f", s.value);
            g.text(font, s.name, x + 6, y, 0xFFCFCFD6, true);
            g.text(font, value, x + w - 6 - font.width(value), y, 0xFFFFFFFF, true);
            int filled = (int) ((s.value - s.min) / (s.max - s.min) * (w - 12));
            g.fill(x + 6, y + 11, x + w - 6, y + 14, 0xFF3A3A44);
            g.fill(x + 6, y + 11, x + 6 + filled, y + 14, 0xFF7CFF8A);
            g.fill(x + 4 + filled, y + 9, x + 8 + filled, y + 16, 0xFFFFFFFF);
            y += h;
        }
    }

    private void drag(double mouseX) {
        double part = Mth.clamp((mouseX - panelX(3) - 6) / (panelWidth() - 12), 0.0, 1.0);
        dragging.value = dragging.min + part * (dragging.max - dragging.min);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging == null) return super.mouseDragged(event, dragX, dragY);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging == null) return super.mouseReleased(event);
        dragging = null;
        Settings.save();
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int w = panelWidth(), rowH = rowHeight();
            int y = TOP + HEADER;
            for (Settings.Slider s : Settings.ALL.values()) {
                if (event.x() >= panelX(3) && event.x() < panelX(3) + w
                        && event.y() >= y && event.y() < y + sliderHeight()) {
                    dragging = s;
                    drag(event.x());
                    return true;
                }
                y += sliderHeight();
            }
            for (int c = 0; c < CATEGORIES.size(); c++) {
                int x = panelX(c);
                if (event.x() < x || event.x() >= x + w) continue;
                List<String> modules = visible(CATEGORIES.get(c));
                int row = Math.floorDiv((int) event.y() - TOP - HEADER, rowH);
                if (row >= 0 && row < modules.size()) {
                    String module = modules.get(row);
                    if (Chicken.READY.contains(module) && !Chicken.ENABLED.remove(module)) {
                        Chicken.ENABLED.add(module);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
