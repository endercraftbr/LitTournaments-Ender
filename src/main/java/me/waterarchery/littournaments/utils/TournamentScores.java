package me.waterarchery.littournaments.utils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TournamentScores {

    public static final long NOT_REGISTERED = -9999L;
    public static final String INCREMENT_HQL =
            "UPDATE TournamentValue t SET t.value = t.value + :point WHERE t.uuid = :uuid AND t.tournamentId = :tournamentId";

    private TournamentScores() {
    }

    public static boolean isRegistered(long storedScore) {
        return storedScore != NOT_REGISTERED;
    }

    public static long storedScore(Long value) {
        return value == null ? NOT_REGISTERED : value;
    }

    public static long incrementMap(ConcurrentHashMap<String, Long> scores, String tournamentId, long point) {
        return scores.compute(tournamentId, (key, current) -> (current == null ? 0L : current) + point);
    }

    public static String incrementUpdateHql() {
        return INCREMENT_HQL;
    }

    public static <T> void replaceLeaderboard(Map<Integer, T> leaderboard, List<T> orderedValues, LeaderboardWriter<T> writer) {
        leaderboard.clear();
        int position = 1;
        for (T value : orderedValues) {
            writer.put(leaderboard, value, position);
            position++;
        }
    }

    @FunctionalInterface
    public interface LeaderboardWriter<T> {
        void put(Map<Integer, T> leaderboard, T value, int position);
    }
}
