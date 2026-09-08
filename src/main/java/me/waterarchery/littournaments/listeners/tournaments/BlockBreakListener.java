package me.waterarchery.littournaments.listeners.tournaments;

import me.waterarchery.littournaments.managers.PointManager;
import me.waterarchery.littournaments.managers.TournamentManager;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.tournaments.BlockBreakTournament;
import me.waterarchery.littournaments.LitTournaments;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.enchantments.Enchantment;

import java.util.List;

public class BlockBreakListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        PointManager pointManager = PointManager.getInstance();
        TournamentManager tournamentManager = TournamentManager.getInstance();
        Player player = event.getPlayer();
        Block block = event.getBlock();
        Material blockType = block.getType();

        boolean sugarCaneOrCactus = blockType == Material.SUGAR_CANE || blockType == Material.CACTUS;
        if (block.getBlockData() instanceof Ageable ageable) {
            if (sugarCaneOrCactus) {
                if (block.hasMetadata("TournamentPlacedBlock")) return;
            } else if (ageable.getAge() != ageable.getMaximumAge()) {
                return;
            }
        } else if (block.hasMetadata("TournamentPlacedBlock")
                || (blockType.name().contains("ORE")
                && player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH))) {
            return;
        }
        World world = block.getWorld();

        List<Tournament> tournaments = tournamentManager.getTournaments(BlockBreakTournament.class);
        for (Tournament tournament : tournaments) {
            pointManager.addPoint(player.getUniqueId(), tournament, world.getName(), blockType.name(), 1);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        boolean sugarCaneOrCactus = block.getType() == Material.SUGAR_CANE || block.getType() == Material.CACTUS;
        if (block.getBlockData() instanceof Ageable && !sugarCaneOrCactus) return;
        block.setMetadata("TournamentPlacedBlock",
                new FixedMetadataValue(LitTournaments.getInstance(), event.getPlayer().getName()));
    }

}
