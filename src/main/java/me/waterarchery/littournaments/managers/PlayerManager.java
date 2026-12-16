package me.waterarchery.littournaments.managers;

import com.chickennw.utils.logger.LoggerFactory;
import com.chickennw.utils.utils.ChatUtils;
import com.chickennw.utils.utils.ConfigUtils;
import lombok.Getter;
import me.waterarchery.littournaments.configurations.LangFile;
import me.waterarchery.littournaments.database.TournamentDatabase;
import me.waterarchery.littournaments.models.JoinChecker;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.TournamentPlayer;
import me.waterarchery.littournaments.utils.TournamentScores;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Getter
public class PlayerManager {

    private static PlayerManager instance;
    private final ConcurrentHashMap<UUID, TournamentPlayer> players = new ConcurrentHashMap<>();
    private final Logger logger = LoggerFactory.getLogger();

    public static PlayerManager getInstance() {
        if (instance == null) instance = new PlayerManager();
        return instance;
    }

    public TournamentPlayer getPlayer(UUID uuid) {
        TournamentPlayer tournamentPlayer = players.get(uuid);
        if (tournamentPlayer != null) return tournamentPlayer;

        return tryToLoadPlayer(uuid);
    }

    private TournamentPlayer tryToLoadPlayer(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        TournamentPlayer tournamentPlayer = new TournamentPlayer(uuid);
        players.put(tournamentPlayer.getUUID(), tournamentPlayer);
        initializePlayer(tournamentPlayer, false);
        return tournamentPlayer;
    }

    public void clearPlayerValues(Tournament tournament) {
        for (TournamentPlayer player : players.values()) {
            if (player.getTournamentValueMap().get(tournament.getIdentifier()) != null)
                player.getTournamentValueMap().replace(tournament.getIdentifier(), 0L);
        }
    }

    public void initializePlayer(TournamentPlayer player, boolean isJoinNow) {
        TournamentManager tournamentManager = TournamentManager.getInstance();
        List<Tournament> tournaments = tournamentManager.getTournaments();
        TournamentDatabase database = TournamentDatabase.getInstance();
        player.setLoading(true);

        CompletableFuture.supplyAsync(() -> {
            HashMap<Tournament, Long> pointMap = new HashMap<>();
            Player bukkitPlayer = Bukkit.getPlayer(player.getUUID());
            try {
                for (Tournament tournament : tournaments) {
                    long point = database.getPoint(player.getUUID(), tournament);
                    if (TournamentScores.isRegistered(point)) {
                        pointMap.put(tournament, point);
                    } else if (isJoinNow) {
                        JoinChecker joinChecker = tournament.getJoinChecker();
                        if (joinChecker.isAutoJoinEnabled() && joinChecker.canJoin(player.getUUID())) {
                            if (joinChecker.isMessageOnAutoJoin() && bukkitPlayer != null) {
                                LangFile langFile = ConfigUtils.get(LangFile.class);
                                ChatUtils.sendPrefixedMessage(bukkitPlayer, langFile.getSuccessfullyRegisteredOnJoin());
                            }
                            player.join(tournament);
                        }
                    }
                }
            } catch (Exception ex) {
                logger.error("Error initializing player {}: {}", player.getUUID(), ex.getMessage());
            }
            return pointMap;
        }, database.getExecutor()).thenAccept((map) -> {
            map.forEach((k, v) -> player.getTournamentValueMap().put(k.getIdentifier(), v));
            player.setLoading(false);
        }).exceptionally(ex -> {
            logger.error("Failed to initialize player {}: {}", player.getUUID(), ex.getMessage());
            player.setLoading(false);
            return null;
        }).orTimeout(30, TimeUnit.SECONDS).exceptionally(ex -> {
            logger.error("Player initialization timeout for {}", player.getUUID());
            player.setLoading(false);
            return null;
        });
    }
}
