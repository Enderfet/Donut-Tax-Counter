package dev.taxtracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Locale;
import java.util.TreeMap;

public class Data {
    // settings
    public boolean enabled = true, sound = true, waitForCombat = true;
    public int scale = 100, yPercent = 12, seconds = 4;
    // today
    public String date = LocalDate.now().toString();
    public double pay, ah, order, biggest;
    public TreeMap<String, Double> history = new TreeMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("taxtracker.json");

    public static Data load() {
        try {
            if (Files.exists(FILE)) {
                Data d = GSON.fromJson(Files.readString(FILE), Data.class);
                if (d != null) return d;
            }
        } catch (Exception e) {
            // keep the broken file so nothing is lost
            try { Files.copy(FILE, FILE.resolveSibling("taxtracker.broken.json")); } catch (Exception ignored) {}
        }
        return new Data();
    }

    public void save() {
        try { Files.writeString(FILE, GSON.toJson(this)); }
        catch (Exception e) { e.printStackTrace(); }
    }

    public double total() { return Math.max(0, pay + ah + order); }

    public void roll() {
        String now = LocalDate.now().toString();
        if (now.equals(date)) return;
        history.put(date, total());
        while (history.size() > 30) history.pollFirstEntry();
        date = now;
        reset();
    }

    public void reset() { pay = ah = order = biggest = 0; save(); }

    public static String money(double v) {
        String[] units = {"", "K", "M", "B", "T"};
        int i = 0;
        while (v >= 999.995 && i < 4) { v /= 1000; i++; }
        String n = String.format(Locale.ROOT, "%.2f", v).replaceAll("\\.?0+$", "");
        return "$" + n + units[i];
    }

    public static double parse(String s) {
        s = s.toLowerCase(Locale.ROOT).replace(",", "").replaceAll("\\.+$", "");
        double mult = 1;
        int i = "kmbt".indexOf(s.charAt(s.length() - 1));
        if (i >= 0) { mult = Math.pow(1000, i + 1); s = s.substring(0, s.length() - 1); }
        return Double.parseDouble(s) * mult;
    }
}
