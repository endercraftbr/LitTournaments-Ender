package me.waterarchery.littournaments.managers;

import com.chickennw.utils.utils.ConfigUtils;
import me.waterarchery.littournaments.configurations.LangFile;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.TournamentLeaderboard;
import me.waterarchery.littournaments.models.TournamentPlayer;
import me.waterarchery.littournaments.models.TournamentValue;

import java.time.Duration;

public class ValueManager {

    private static ValueManager instance;

    public static ValueManager getInstance() {
        if (instance == null) instance = new ValueManager();
        return instance;
    }

    private ValueManager() {
    }

    public String getPlayerScore(TournamentPlayer tournamentPlayer, Tournament tournament) {
        if (tournamentPlayer.isRegistered(tournament))
            return String.valueOf(tournamentPlayer.getTournamentValueMap().get(tournament.getIdentifier()));

        return String.valueOf(0);
    }

    public String getPlayerPosition(TournamentPlayer tournamentPlayer, Tournament tournament) {
        if (tournamentPlayer.isRegistered(tournament)) return String.valueOf(tournament.getLeaderboard().getPlayerPos(tournamentPlayer));

        LangFile langFile = ConfigUtils.get(LangFile.class);
        String message = langFile.getPlaceholders().getNotRegistered();
        return message != null ? message : "Not Registered";
    }

    public String getPlayerNameWithPosition(int position, Tournament tournament) {
        TournamentLeaderboard leaderboard = tournament.getLeaderboard();
        TournamentValue value = leaderboard.getPlayer(position).orElse(null);

        if (value != null && value.getName() != null) return value.getName();

        LangFile langFile = ConfigUtils.get(LangFile.class);
        String message = langFile.getPlaceholders().getNone();
        return message != null ? message : "Carregando...";
    }

    public long getPlayerScoreWithPosition(int position, Tournament tournament) {
        TournamentLeaderboard leaderboard = tournament.getLeaderboard();
        TournamentValue value = leaderboard.getPlayer(position).orElse(null);

        if (value != null) return value.getValue();
        return 0;
    }

    public String getRemainingTime(Tournament tournament) {
        LangFile langFile = ConfigUtils.get(LangFile.class);
        if (!tournament.isActive()) {
            String message = langFile.getPlaceholders().getNotActive();
            return message != null ? message : "Not Active";
        }

        String remainingTime = langFile.getPlaceholders().getRemainingTime();
        if (remainingTime == null) remainingTime = "%day%d %hour%h %minute%m";
        Duration remaining = tournament.getRemainingTime();

        return remainingTime.replace("%day%", remaining.toDaysPart() + "")
                .replace("%hour%", remaining.toHoursPart() + "")
                .replace("%minute%", remaining.toMinutesPart() + "");
    }
}
