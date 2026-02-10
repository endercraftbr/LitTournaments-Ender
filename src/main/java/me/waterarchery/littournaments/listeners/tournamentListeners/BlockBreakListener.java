package me.waterarchery.littournaments.listeners.tournamentListeners;

import me.waterarchery.litlibs.libs.xseries.XBlock;
import me.waterarchery.littournaments.LitTournaments;
import me.waterarchery.littournaments.handlers.PointHandler;
import me.waterarchery.littournaments.handlers.TournamentHandler;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.tournaments.BlockBreakTournament;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.ArrayList;
import java.util.List;

public class BlockBreakListener implements Listener {

    private final List<Location> placedBlocksCache = new ArrayList<>();

    public BlockBreakListener() {
        Bukkit.getScheduler().runTaskTimerAsynchronously(LitTournaments.getInstance(), () -> {
            placedBlocksCache.clear();
        }, 20*60, 20*60);
    }

    @EventHandler (priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        PointHandler pointHandler = PointHandler.getInstance();
        TournamentHandler tournamentHandler = TournamentHandler.getInstance();
        Player player = event.getPlayer();
        Block block = event.getBlock();
        Material blockType = block.getType();
        
        boolean isSugarCaneOrCactus = blockType == Material.SUGAR_CANE || blockType == Material.CACTUS;
        
        if (block.getBlockData() instanceof Ageable a) {
            // Cana-de-açúcar e cactos são tratados como blocos sólidos normais
            if (isSugarCaneOrCactus) {
                if (block.hasMetadata("TournamentPlacedBlock")) return;
            } else {
                // Para outras plantas Ageable, verificar idade máxima
                if (a.getAge() != a.getMaximumAge()) {
                    return;
                }
            }
        } else {
            if (block.hasMetadata("TournamentPlacedBlock") || (blockType.name().contains("ORE") && player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH))) return;
        }

        World world = block.getWorld();

        List<Tournament> tournaments = tournamentHandler.getTournaments(BlockBreakTournament.class);
        for (Tournament tournament : tournaments) {
            pointHandler.addPoint(player.getUniqueId(), tournament, world.getName(), blockType.name(), 1);
        }
    }

    @EventHandler (priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        Material blockType = block.getType();
        boolean isSugarCaneOrCactus = blockType == Material.SUGAR_CANE || blockType == Material.CACTUS;
        
        // Cana-de-açúcar e cactos precisam da metadata, outras plantas Ageable não
        if (block.getBlockData() instanceof Ageable && !isSugarCaneOrCactus) return;
        
        block.setMetadata("TournamentPlacedBlock", new FixedMetadataValue(LitTournaments.getInstance(), event.getPlayer().getName()));
    }

}
