package me.waterarchery.littournaments.listeners.tournaments;

import me.waterarchery.littournaments.managers.PointManager;
import me.waterarchery.littournaments.managers.TournamentManager;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.tournaments.ItemCraftTournament;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ItemCraftListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemCraft(CraftItemEvent event) {
        PointManager pointManager = PointManager.getInstance();
        TournamentManager tournamentManager = TournamentManager.getInstance();

        if (event.getWhoClicked() instanceof Player player) {
            ItemStack itemStack = event.getCurrentItem();
            World world = player.getWorld();
            if (itemStack == null) return;
            int points = calculateCraftedAmount(event);
            List<Tournament> tournaments = tournamentManager.getTournaments(ItemCraftTournament.class);
            for (Tournament tournament : tournaments) {
                pointManager.addPoint(player.getUniqueId(), tournament, world.getName(), itemStack.getType().name(), points);
            }
        }
    }

    private int calculateCraftedAmount(CraftItemEvent event) {
        ItemStack result = event.getCurrentItem();
        if (result == null || !event.isShiftClick()) return result == null ? 1 : result.getAmount();

        Recipe recipe = event.getRecipe();
        Map<org.bukkit.Material, Integer> required = recipe == null
                ? Map.of() : getRequiredIngredients(recipe);
        Map<org.bukkit.Material, Integer> available = getAvailableIngredients(event);
        int maxCrafts = Integer.MAX_VALUE;
        for (Map.Entry<org.bukkit.Material, Integer> entry : required.entrySet()) {
            maxCrafts = Math.min(maxCrafts,
                    available.getOrDefault(entry.getKey(), 0) / entry.getValue());
        }
        if (maxCrafts == Integer.MAX_VALUE) {
            maxCrafts = available.values().stream().min(Integer::compareTo).orElse(1);
        }
        return Math.min(maxCrafts * result.getAmount(), result.getType().getMaxStackSize());
    }

    private Map<org.bukkit.Material, Integer> getRequiredIngredients(Recipe recipe) {
        Map<org.bukkit.Material, Integer> ingredients = new HashMap<>();
        try {
            if (recipe.getClass().getSimpleName().contains("Shaped")) {
                java.lang.reflect.Method method = recipe.getClass().getMethod("getIngredientMap");
                @SuppressWarnings("unchecked")
                Map<Character, ItemStack> map = (Map<Character, ItemStack>) method.invoke(recipe);
                map.values().forEach(item -> addIngredient(ingredients, item));
            } else if (recipe.getClass().getSimpleName().contains("Shapeless")) {
                java.lang.reflect.Method method = recipe.getClass().getMethod("getIngredientList");
                @SuppressWarnings("unchecked")
                List<ItemStack> list = (List<ItemStack>) method.invoke(recipe);
                list.forEach(item -> addIngredient(ingredients, item));
            }
        } catch (ReflectiveOperationException ignored) {
            return Map.of();
        }
        return ingredients;
    }

    private void addIngredient(Map<org.bukkit.Material, Integer> ingredients, ItemStack item) {
        if (item != null && !item.getType().isAir()) {
            ingredients.merge(item.getType(), 1, Integer::sum);
        }
    }

    private Map<org.bukkit.Material, Integer> getAvailableIngredients(CraftItemEvent event) {
        Map<org.bukkit.Material, Integer> ingredients = new HashMap<>();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = event.getInventory().getItem(slot);
            if (item != null && !item.getType().isAir()) {
                ingredients.merge(item.getType(), item.getAmount(), Integer::sum);
            }
        }
        return ingredients;
    }

}
