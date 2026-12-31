package chicken;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** The slider values. They are saved in config/chickenclient.properties. */
public final class Settings {
    public static final class Slider {
        public final String name;
        public final double min, max;
        public double value;

        private Slider(String name, double min, double max, double value) {
            this.name = name;
            this.min = min;
            this.max = max;
            this.value = value;
        }
    }

    public static final Map<String, Slider> ALL = new LinkedHashMap<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("chickenclient.properties");

    static {
        add("Speed", 1, 3, 1.3);
        add("Jump Power", 0.42, 1.5, 0.7);
        add("Long Jump", 1.2, 4, 2.5);
        add("Fly Speed", 0.1, 2, 0.5);
        add("Elytra Speed", 0.5, 3, 1.2);
        add("Step Height", 1, 3, 1);
        add("Reach", 3, 6, 4);
        add("Hitbox Size", 0, 1, 0.2);
        add("Knockback", 0, 1, 0.2);
        add("Aim Strength", 0.05, 1, 0.25);
        add("Gapple Health", 4, 19, 12);
        add("ESP Range", 8, 48, 24);
        load();
    }

    private Settings() {}

    private static void add(String name, double min, double max, double value) {
        ALL.put(name, new Slider(name, min, max, value));
    }

    public static double get(String name) { return ALL.get(name).value; }

    private static void load() {
        if (!Files.exists(FILE)) return;
        Properties saved = new Properties();
        try (Reader in = Files.newBufferedReader(FILE)) {
            saved.load(in);
            for (Slider s : ALL.values()) {
                String text = saved.getProperty(s.name);
                if (text != null) s.value = Math.max(s.min, Math.min(s.max, Double.parseDouble(text)));
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Chicken Client: could not read settings: " + e);
        }
    }

    public static void save() {
        Properties out = new Properties();
        for (Slider s : ALL.values()) out.setProperty(s.name, String.valueOf(s.value));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            out.store(w, "Chicken Client");
        } catch (IOException e) {
            System.err.println("Chicken Client: could not save settings: " + e);
        }
    }
}
