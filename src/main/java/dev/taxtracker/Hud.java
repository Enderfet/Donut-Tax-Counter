package dev.taxtracker;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

public class Hud {
    private static double from, change;
    private static long start = -1, lastCombat;
    private static boolean pending;

    static void show(double before, double delta) {
        if (!TaxTracker.data.enabled) return;
        if (!pending) { from = before; change = 0; }
        change += delta;
        pending = true;
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.player == null) return;
        if (mc.player.hurtTime > 0 || (mc.screen == null && mc.options.keyAttack.isDown())) lastCombat = now;
        if (!pending || (TaxTracker.data.waitForCombat && now - lastCombat < 5000)) return;
        pending = false;
        start = now;
        if (TaxTracker.data.sound) {
            // bigger loss, deeper sound
            float pitch = (float) Math.max(0.5, 1.6 - Math.log10(Math.max(1, Math.abs(change))) * 0.12);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, 0.6f));
        }
    }

    static String rank(double t) {
        if (t <= 0) return "Untouched";
        if (t < 10_000) return "Pocket Change";
        if (t < 1_000_000) return "Taxpayer";
        if (t < 20_000_000) return "Big Spender";
        return "The Government Thanks You";
    }

    static int color(double t) {
        return t < 10_000 ? 0x55FF99 : t < 1_000_000 ? 0xFFD84D : t < 20_000_000 ? 0xFF9933 : 0xFF4D6D;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Data d = TaxTracker.data;
        if (start < 0 || !d.enabled) return;
        long age = System.currentTimeMillis() - start, life = d.seconds * 1000L;
        if (age > life) { start = -1; return; }
        var font = Minecraft.getInstance().font;

        double roll = 1 - Math.pow(1 - Math.min(1, age / 900.0), 3);
        String msg = "tax lost today: " + Data.money(Math.max(0, from + change * roll));
        String rank = rank(d.total());
        int w = Math.max(font.width(msg), font.width(rank)) + 16, h = 30;

        double in = Math.min(1, age / 300.0), out = Math.min(1, (life - age) / 300.0);
        double slide = 1 - Math.pow(1 - Math.min(in, out), 3);
        float s = d.scale / 100f;
        float x = (float) (g.guiWidth() - (w + 4) * s * slide);
        float y = g.guiHeight() * d.yPercent / 100f;

        int rgb = color(d.total());
        int glow = (int) (150 + 100 * Math.sin(age / 150.0));

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        g.fill(-1, -1, w + 1, h + 1, (glow / 3 << 24) | rgb);
        g.fill(0, 0, w, h, 0xC0101018);
        g.fill(0, 0, 3, h, 0xFF000000 | rgb);
        // coin shower
        if (change > 0 && age < 1500) {
            for (int i = 0; i < 14; i++) {
                int cx = 6 + (i * 37) % (w - 10);
                int cy = (int) (age / (28.0 + i % 5 * 7)) - i * 3;
                if (cy >= 0 && cy < h - 3) g.fill(cx, cy, cx + 2, cy + 3, 0x90FFD700);
            }
        }
        g.drawString(font, msg, 8, 6, 0xFFFFFFFF, true);
        g.drawString(font, rank, 8, 17, 0xFF000000 | rgb, true);
        // time left bar
        g.fill(3, h - 1, 3 + (int) ((w - 3) * (1 - (double) age / life)), h, 0xFF000000 | rgb);
        // floating loss
        if (change != 0 && age < 1600) {
            String f = (change > 0 ? "-" : "+") + Data.money(Math.abs(change));
            int alpha = (int) (255 * (1 - age / 1600.0));
            if (alpha > 8) g.drawString(font, f, w - font.width(f), h + 3 + (int) (age / 120),
                (alpha << 24) | (change > 0 ? 0xFF5555 : 0x55FF55), true);
        }
        g.pose().popMatrix();
    }
}
