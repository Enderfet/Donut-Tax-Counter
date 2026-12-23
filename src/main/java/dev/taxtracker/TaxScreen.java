package dev.taxtracker;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.LocalDate;
import java.util.function.Supplier;

public class TaxScreen extends Screen {
    private final Screen parent;
    private final Data d = TaxTracker.data;
    private boolean confirm;

    public TaxScreen(Screen parent) {
        super(Component.literal("Donut Tax Tracker"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        d.roll();
        option(0, 0, () -> "Tracker: " + onOff(d.enabled), () -> d.enabled = !d.enabled);
        option(1, 0, () -> "Sound: " + onOff(d.sound), () -> d.sound = !d.sound);
        option(0, 1, () -> "Wait out fights: " + onOff(d.waitForCombat), () -> d.waitForCombat = !d.waitForCombat);
        option(1, 1, () -> "Size: " + d.scale + "%", () -> d.scale = d.scale >= 125 ? 50 : d.scale + 25);
        option(0, 2, () -> "Height: " + d.yPercent + "% down", () -> d.yPercent = d.yPercent >= 72 ? 2 : d.yPercent + 10);
        option(1, 2, () -> "Stays: " + d.seconds + "s", () -> d.seconds = d.seconds >= 8 ? 2 : d.seconds + 1);

        addRenderableWidget(Button.builder(Component.literal("Test popup"), b -> {
            minecraft.setScreen(null);
            Hud.show(d.total(), 0);
        }).bounds(width / 2 - 48, 88, 98, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Reset today"), b -> {
            if (confirm) { d.reset(); b.setMessage(Component.literal("Reset!")); }
            else b.setMessage(Component.literal("Click to confirm"));
            confirm = !confirm;
        }).bounds(width / 2 + 56, 88, 98, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(width / 2 - 75, height - 24, 150, 20).build());
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    private void option(int col, int row, Supplier<String> label, Runnable click) {
        addRenderableWidget(Button.builder(Component.literal(label.get()), b -> {
            click.run();
            d.save();
            b.setMessage(Component.literal(label.get()));
        }).bounds(width / 2 - 154 + col * 158, 22 + row * 22, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int c = width / 2;
        g.drawCenteredString(font, title, c, 8, 0xFFFFD84D);
        g.drawCenteredString(font, "Today: " + Data.money(d.total()) + "  •  " + Hud.rank(d.total()),
            c, 114, 0xFF000000 | Hud.color(d.total()));
        g.drawCenteredString(font, "pay " + Data.money(d.pay) + "   ah " + Data.money(d.ah)
            + "   order " + Data.money(d.order) + "   biggest " + Data.money(d.biggest), c, 126, 0xFFCCCCCC);

        // last 7 days
        double[] v = new double[7];
        double max = 1;
        for (int i = 0; i < 7; i++) {
            v[i] = i == 6 ? d.total() : d.history.getOrDefault(LocalDate.now().minusDays(6 - i).toString(), 0.0);
            max = Math.max(max, v[i]);
        }
        int base = height - 40, tall = Math.max(10, base - 150);
        for (int i = 0; i < 7; i++) {
            int x = c - 139 + i * 40, h = (int) (v[i] / max * Math.min(tall, 70));
            g.fill(x, base - h - 1, x + 30, base, 0xFF000000 | Hud.color(v[i]));
            g.drawCenteredString(font, LocalDate.now().minusDays(6 - i).getDayOfWeek().name().substring(0, 3),
                x + 15, base + 3, 0xFF999999);
        }
    }

    @Override
    public void onClose() {
        d.save();
        minecraft.setScreen(parent);
    }
}
