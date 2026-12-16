package me.waterarchery.littournaments.utils;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TournamentScoresTest {

    @Test
    void missingRowIsNotRegistered() {
        assertFalse(TournamentScores.isRegistered(TournamentScores.NOT_REGISTERED));
        assertTrue(TournamentScores.isRegistered(0L));
        assertTrue(TournamentScores.isRegistered(23788L));
    }

    @Test
    void storedScoreFallsBackToNotRegisteredWhenMissing() {
        assertEquals(TournamentScores.NOT_REGISTERED, TournamentScores.storedScore(null));
        assertEquals(42L, TournamentScores.storedScore(42L));
        assertEquals(0L, TournamentScores.storedScore(0L));
    }

    @Test
    void incrementMapAddsAtomicallyUnderContention() throws InterruptedException {
        ConcurrentHashMap<String, Long> map = new ConcurrentHashMap<>();
        map.put("britadeira", 0L);

        int threads = 32;
        int incrementsPerThread = 1000;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int n = 0; n < incrementsPerThread; n++) {
                        TournamentScores.incrementMap(map, "britadeira", 1L);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertEquals(threads * (long) incrementsPerThread, map.get("britadeira"));
    }

    @Test
    void incrementSqlAddsToExistingScoreInsteadOfReplacingIt() {
        String sql = TournamentScores.incrementUpdateHql();

        assertTrue(sql.contains("t.value = t.value + :point"));
        assertTrue(sql.contains("t.uuid = :uuid"));
        assertTrue(sql.contains("t.tournamentId = :tournamentId"));
    }

    @Test
    void replacingLeaderboardDropsStalePositions() {
        ConcurrentHashMap<Integer, String> board = new ConcurrentHashMap<>();
        board.put(1, "old-first");
        board.put(5, "stale");

        List<String> results = List.of("new-first", "new-second");
        TournamentScores.replaceLeaderboard(board, results, (map, value, pos) -> map.put(pos, value));

        assertEquals("new-first", board.get(1));
        assertEquals("new-second", board.get(2));
        assertFalse(board.containsKey(5));
    }
}
