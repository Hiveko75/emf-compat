package strm.essentialemfcompat;

import com.google.gson.GsonBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Client-only snapshot of Essential's catalog. No account, outfit or unlock data. */
final class CosmeticCatalog {
    private CosmeticCatalog() {}

    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(LiteralArgumentBuilder.<FabricClientCommandSource>literal("emfcompat")
                        .then(LiteralArgumentBuilder.<FabricClientCommandSource>literal("catalog")
                        .executes(command -> export(command.getSource())))));
    }

    private static int export(FabricClientCommandSource source) {
        try {
            Report report = snapshot();
            var logs = Files.createDirectories(FabricLoader.getInstance().getGameDir().resolve("logs"));
            String name = "emf-compat-catalog-" + System.currentTimeMillis() + ".json";
            var json = new GsonBuilder().setPrettyPrinting().create().toJson(report);
            Files.writeString(logs.resolve(name), json, StandardOpenOption.CREATE_NEW);
            source.sendFeedback(Component.literal("logs/" + name + " (" + report.total() + ")"));
            return 1;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException | IOException failure) {
            LoggerFactory.getLogger("EMF Compat: Essential").warn("Cannot export the cosmetic catalog", failure);
            source.sendError(Component.translatable("command.failed").append(" (logs/latest.log)"));
            return 0;
        }
    }

    record Entry(String id, String displayName, Map<String, String> categories, String slot,
                 boolean backCategory, boolean wingsCategory, boolean matchesWingSlot) {
        boolean priority() {
            return backCategory || wingsCategory || matchesWingSlot || "BACK".equals(slot);
        }
    }

    record Report(int total, long backCategoryCount, long wingsCategoryCount, long backInWingsSlotCount,
                  List<Entry> cosmetics) {}

    static Entry entry(String id, String name, Map<String, String> categories, String slot) {
        return new Entry(id, name, categories, slot, matches(categories, "Back"),
                matches(categories, "Wings"), EssentialWings.isWingSlot(slot));
    }

    private static boolean matches(Map<String, String> categories, String name) {
        return categories.entrySet().stream().anyMatch(c ->
                name.equalsIgnoreCase(c.getKey()) || name.equalsIgnoreCase(c.getValue()));
    }

    // Essential is added by its own loader. Resolve public APIs only when the command runs.
    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("gg.essential." + name, false, CosmeticCatalog.class.getClassLoader());
    }

    private static Report snapshot() throws ReflectiveOperationException {
        var essential = type("Essential");
        var instance = essential.getMethod("getInstance").invoke(null);
        var connection = essential.getMethod("getConnectionManager").invoke(instance);
        var manager = type("network.connectionmanager.ConnectionManager")
                .getMethod("getCosmeticsManager").invoke(connection);
        var managerType = type("network.connectionmanager.cosmetics.CosmeticsManager");
        var read = type("gui.elementa.state.v2.State").getMethod("getUntracked");
        if (!Boolean.TRUE.equals(read.invoke(managerType.getMethod("getCosmeticsLoaded").invoke(manager)))) {
            throw new IllegalStateException("Open Essential's wardrobe and wait for the catalog to load first.");
        }
        var data = managerType.getMethod("getCosmeticsData").invoke(manager);
        var dataType = type("network.connectionmanager.cosmetics.CosmeticsData");
        var categories = (List<?>) read.invoke(dataType.getMethod("getCategories").invoke(data));
        var cosmetics = (List<?>) read.invoke(dataType.getMethod("getCosmetics").invoke(data));
        if (categories.isEmpty() || cosmetics.isEmpty()) throw new IllegalStateException("Empty Essential catalog");

        var category = type("mod.cosmetics.CosmeticCategory");
        var categoryId = category.getMethod("getId");
        var categoryNames = category.getMethod("getDisplayNames");
        Map<String, String> labels = new TreeMap<>();
        for (Object item : categories) {
            String id = (String) categoryId.invoke(item);
            Object label = ((Map<?, ?>) categoryNames.invoke(item)).get("en_us");
            labels.put(id, label instanceof String text ? text : id);
        }

        var cosmetic = type("network.cosmetics.Cosmetic");
        var id = cosmetic.getMethod("getId");
        var name = cosmetic.getMethod("getDisplayName");
        var membership = cosmetic.getMethod("getCategories");
        var slot = cosmetic.getMethod("getSlot");
        var slotId = type("mod.cosmetics.CosmeticSlot").getMethod("getId");
        List<Entry> rows = new ArrayList<>(cosmetics.size());
        for (Object item : cosmetics) {
            Map<String, String> names = new TreeMap<>();
            for (Object key : ((Map<?, ?>) membership.invoke(item)).keySet()) {
                String keyId = (String) key;
                names.put(keyId, labels.getOrDefault(keyId, keyId));
            }
            rows.add(entry((String) id.invoke(item), (String) name.invoke(item), names,
                    (String) slotId.invoke(slot.invoke(item))));
        }
        return summarize(rows);
    }

    static Report summarize(List<Entry> rows) {
        rows = rows.stream().sorted(Comparator.comparing(Entry::priority).reversed()
                .thenComparing(Entry::id)).toList();
        return new Report(rows.size(), rows.stream().filter(Entry::backCategory).count(),
                rows.stream().filter(Entry::wingsCategory).count(),
                rows.stream().filter(row -> row.backCategory() && row.matchesWingSlot()).count(), rows);
    }
}
