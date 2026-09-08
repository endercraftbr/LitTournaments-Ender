package me.waterarchery.littournaments.guis;

import me.waterarchery.litlibs.LitLibs;
import me.waterarchery.litlibs.configuration.ConfigManager;
import me.waterarchery.litlibs.libs.adventure.text.Component;
import me.waterarchery.litlibs.libs.gui.builder.item.ItemBuilder;
import me.waterarchery.litlibs.libs.gui.guis.Gui;
import me.waterarchery.litlibs.libs.gui.guis.GuiItem;
import me.waterarchery.litlibs.libs.gui.guis.PaginatedGui;
import me.waterarchery.littournaments.LitTournaments;
import me.waterarchery.littournaments.handlers.*;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.TournamentPlayer;
import me.waterarchery.littournaments.models.TournamentValue;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LeaderboardGUI {

    private static final int PLAYER_ITEMS_BATCH_SIZE = 5;
    private static final Map<UUID, ItemStack> playerTemplateCache = new ConcurrentHashMap<>();
    private static final Map<UUID, String> playerNameCache = new ConcurrentHashMap<>();

    public static void openMenu(Player player, Tournament tournament, boolean sendMessage) {
        GUIHandler guiHandler = GUIHandler.getInstance();
        ConfigManager manager = FileHandler.getLeaderboardMenu();
        FileConfiguration yml = manager.getYml();
        LitLibs libs = LitTournaments.getLitLibs();

        if (sendMessage) libs.getMessageHandler().sendLangMessage(player, "LoadingLeaderboard");

        int ownPlayerSlot = yml.getInt("Items.ownPlayer.Slot");
        PaginatedGui gui = buildShell(guiHandler, manager, yml, tournament, ownPlayerSlot);
        gui.clearPageItems();
        gui.open(player);

        Bukkit.getScheduler().runTaskAsynchronously(LitTournaments.getInstance(), () -> {
            GuiItem ownPlayerItem = buildOwnPlayerItem(guiHandler, manager, player, tournament);
            List<LeaderboardEntry> playerSnapshot = getPlayerSnapshot(tournament);

            Bukkit.getScheduler().runTask(LitTournaments.getInstance(), () -> {
                if (!isMenuStillOpen(player, gui)) return;

                gui.setItem(ownPlayerSlot, ownPlayerItem);
                gui.update();
                loadPlayerItemsInBatches(player, gui, guiHandler, manager, playerSnapshot, 0);
            });
        });
    }

    private static PaginatedGui buildShell(GUIHandler guiHandler, ConfigManager manager,
                                           FileConfiguration yml, Tournament tournament, int ownPlayerSlot) {
        String title = guiHandler.getMenuTitle(manager).replace("%tournament%", tournament.getCoolName());
        int size = guiHandler.getMenuSize(manager);

        PaginatedGui gui = Gui.paginated()
                .title(Component.text(title))
                .rows(size)
                .disableAllInteractions()
                .create();

        ItemStack nextPageItem = guiHandler.craftItemStack(manager, "nextPage", "Items", null);
        ItemStack previousPageItem = guiHandler.craftItemStack(manager, "previousPage", "Items", null);
        int nextPageSlot = yml.getInt("Items.nextPage.Slot");
        int previousPageSlot = yml.getInt("Items.previousPage.Slot");

        gui.setItem(nextPageSlot, ItemBuilder.from(nextPageItem).asGuiItem(event -> gui.next()));
        gui.setItem(previousPageSlot, ItemBuilder.from(previousPageItem).asGuiItem(event -> gui.previous()));
        guiHandler.decorateGUI(yml, gui, manager);

        ItemStack loadingItem = new ItemStack(Material.CLOCK);
        ItemMeta loadingMeta = loadingItem.getItemMeta();
        if (loadingMeta != null) {
            loadingMeta.setDisplayName("§7Carregando...");
            loadingMeta.setLore(List.of("§7Aguarde enquanto os jogadores são carregados."));
            loadingItem.setItemMeta(loadingMeta);
        }
        gui.setItem(ownPlayerSlot, ItemBuilder.from(loadingItem).asGuiItem());

        return gui;
    }

    private static GuiItem buildOwnPlayerItem(GUIHandler guiHandler, ConfigManager manager,
                                              Player player, Tournament tournament) {
        PlayerHandler playerHandler = PlayerHandler.getInstance();
        ValueHandler valueHandler = ValueHandler.getInstance();

        ItemStack ownPlayer = guiHandler.craftItemStack(manager, "ownPlayer", "Items", player.getUniqueId());
        TournamentPlayer tournamentPlayer = playerHandler.getPlayer(player.getUniqueId());
        String score = valueHandler.getPlayerScore(tournamentPlayer, tournament);
        String pos = valueHandler.getPlayerPosition(tournamentPlayer, tournament);

        parseItemLore(ownPlayer, getPlayerName(player), score, pos);
        return ItemBuilder.from(ownPlayer).asGuiItem();
    }

    private static List<LeaderboardEntry> getPlayerSnapshot(Tournament tournament) {
        List<LeaderboardEntry> snapshot = new ArrayList<>();
        int limit = LitTournaments.getInstance().getConfig().getInt("LeaderboardLimit");

        for (int position = 1; position <= limit; position++) {
            TournamentValue value = tournament.getLeaderboard().getPlayer(position).orElse(null);
            if (value != null) snapshot.add(new LeaderboardEntry(value, position));
        }

        return snapshot;
    }

    private static void loadPlayerItemsInBatches(Player player, PaginatedGui gui, GUIHandler guiHandler,
                                                 ConfigManager manager, List<LeaderboardEntry> snapshot,
                                                 int startIndex) {
        if (startIndex >= snapshot.size() || !isMenuStillOpen(player, gui)) return;

        Bukkit.getScheduler().runTaskAsynchronously(LitTournaments.getInstance(), () -> {
            List<GuiItem> batchItems = new ArrayList<>();
            int endIndex = Math.min(startIndex + PLAYER_ITEMS_BATCH_SIZE, snapshot.size());

            for (int i = startIndex; i < endIndex; i++) {
                LeaderboardEntry entry = snapshot.get(i);
                TournamentValue value = entry.value();
                ItemStack itemStack = getCachedPlayerTemplate(guiHandler, manager, value.getUuid());
                String playerName = getCachedPlayerName(value.getUuid());

                parseItemLore(itemStack, playerName, String.valueOf(value.getValue()), String.valueOf(entry.position()));

                GuiItem guiItem = ItemBuilder.from(itemStack)
                        .flags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS)
                        .asGuiItem();
                batchItems.add(guiItem);
            }

            Bukkit.getScheduler().runTask(LitTournaments.getInstance(), () -> {
                if (!isMenuStillOpen(player, gui)) return;

                for (GuiItem item : batchItems) {
                    gui.addItem(item);
                }
                gui.update();

                Bukkit.getScheduler().runTaskLater(LitTournaments.getInstance(), () ->
                        loadPlayerItemsInBatches(player, gui, guiHandler, manager, snapshot, endIndex), 1L);
            });
        });
    }

    private static ItemStack getCachedPlayerTemplate(GUIHandler guiHandler, ConfigManager manager, UUID uuid) {
        return playerTemplateCache.computeIfAbsent(uuid,
                playerUuid -> guiHandler.craftItemStack(manager, "playerTemplate", "Items", playerUuid)).clone();
    }

    private static String getCachedPlayerName(UUID uuid) {
        return playerNameCache.computeIfAbsent(uuid, playerUuid -> {
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerUuid);
            return getPlayerName(offlinePlayer);
        });
    }

    private static String getPlayerName(OfflinePlayer player) {
        if (player == null || player.getName() == null) return "Desconhecido";
        return player.getName();
    }

    private static boolean isMenuStillOpen(Player player, PaginatedGui gui) {
        return player.isOnline() && player.getOpenInventory().getTopInventory().equals(gui.getInventory());
    }

    private static void parseItemLore(ItemStack itemStack, String playerName, String value, String pos) {
        ItemMeta itemMeta = itemStack.getItemMeta();
        List<String> newLore = new ArrayList<>();

        assert itemMeta != null;
        itemMeta.setDisplayName(itemMeta.getDisplayName().replace("%player%", playerName));

        itemMeta.getLore().forEach(part -> newLore.add(part
                .replace("%name%", playerName)
                .replace("%stat%", value)
                .replace("%position%", pos)));
        itemMeta.setLore(newLore);
        itemStack.setItemMeta(itemMeta);
    }

    private record LeaderboardEntry(TournamentValue value, int position) {
    }

}
