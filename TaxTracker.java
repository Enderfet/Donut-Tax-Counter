package dev.taxtracker;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class TaxTracker implements ClientModInitializer {
    public static Data data;
    private static final Pattern TAX =
        Pattern.compile("\\(\\+[^\\d()]*([\\d,.]+\\s*[kmbt]?)[^a-z()]*tax\\s*\\)", Pattern.CASE_INSENSITIVE);

    @Override
    public void onInitializeClient() {
        data = Data.load();
        data.roll();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && onDonut()) read(message.getString());
        });
        ClientTickEvents.END_CLIENT_TICK.register(Hud::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("taxtracker", "popup"), Hud::render);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            var add = literal("add");
            for (String type : new String[]{"pay", "ah", "order"}) {
                add.then(literal(type).then(argument("amount", StringArgumentType.word()).executes(c -> {
                    try { record(type, Data.parse(StringArgumentType.getString(c, "amount"))); }
                    catch (Exception e) { return 0; }
                    return 1;
                })));
            }
            dispatcher.register(literal("taxtracker").then(add)
                .then(literal("test").executes(c -> { Hud.show(data.total(), 0); return 1; }))
                .then(literal("reset").executes(c -> { data.reset(); Hud.show(0, 0); return 1; })));
        });
    }

    private static boolean onDonut() {
        var server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip.toLowerCase().contains("donutsmp");
    }

    private static void read(String raw) {
        String text = raw.replaceAll("§.", "").replaceAll("\\p{Cf}", "")
            .replaceAll("[\\s\\p{Z}]+", " ").trim();
        String lower = text.toLowerCase();
        if (lower.contains("tax") || text.contains("$")) log(text);
        // player chat has a "name:" prefix, so this stops people faking tax lines
        if (!data.enabled || text.contains(":")) return;
        Matcher m = TAX.matcher(text);
        if (!m.find()) return;
        double tax;
        try { tax = Data.parse(m.group(1).replace(" ", "")); }
        catch (Exception e) { return; }
        String type = lower.contains("refund") || lower.contains("cancel") ? "refund"
            : lower.startsWith("you paid") || lower.startsWith("you sent") ? "pay"
            : lower.contains("auction") ? "ah"
            : lower.contains("order") ? "order" : "pay";
        record(type, tax);
    }

    static void record(String type, double tax) {
        data.roll();
        double before = data.total();
        switch (type) {
            case "pay" -> data.pay += tax;
            case "ah" -> data.ah += tax;
            case "order" -> data.order += tax;
            default -> data.order = Math.max(0, data.order - tax);
        }
        if (!type.equals("refund")) data.biggest = Math.max(data.biggest, tax);
        data.save();
        Hud.show(before, type.equals("refund") ? -tax : tax);
    }

    // recent money messages, for fixing patterns that don't match
    private static void log(String line) {
        try {
            var file = FabricLoader.getInstance().getConfigDir().resolve("taxtracker-seen.log");
            if (Files.exists(file) && Files.size(file) > 50_000) Files.delete(file);
            Files.writeString(file, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {}
    }
}
