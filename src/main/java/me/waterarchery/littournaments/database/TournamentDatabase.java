package me.waterarchery.littournaments.database;

import com.chickennw.utils.database.sql.Database;
import com.chickennw.utils.models.config.database.DatabaseConfiguration;
import com.chickennw.utils.utils.ConfigUtils;
import me.waterarchery.littournaments.LitTournaments;
import me.waterarchery.littournaments.configurations.ConfigFile;
import me.waterarchery.littournaments.models.Tournament;
import me.waterarchery.littournaments.models.TournamentLeaderboard;
import me.waterarchery.littournaments.models.TournamentValue;
import me.waterarchery.littournaments.utils.TournamentScores;
import org.bukkit.plugin.java.JavaPlugin;
import org.hibernate.Session;
import org.hibernate.Transaction;

import jakarta.persistence.PersistenceException;
import java.util.List;
import java.util.UUID;

public class TournamentDatabase extends Database {

    private static TournamentDatabase instance;

    public static TournamentDatabase getInstance() {
        if (instance == null) {
            ConfigFile configFile = ConfigUtils.get(ConfigFile.class);
            instance = new TournamentDatabase(LitTournaments.getInstance(), configFile.getDatabase());
        }
        return instance;
    }

    private TournamentDatabase(JavaPlugin plugin, DatabaseConfiguration databaseConfiguration) {
        super(plugin, databaseConfiguration);
    }

    public void load(List<Tournament> tournaments) {
        tournaments.forEach(this::reloadLeaderboard);
    }

    public void addPoint(UUID uuid, Tournament tournament, long point) {
        executor.submit(() -> {
            try {
                addPointAtomic(uuid, tournament.getIdentifier(), point);
            } catch (Exception ex) {
                logger.error("Failed to add {} point(s) for {} in {}", point, uuid, tournament.getIdentifier(), ex);
            }
        });
    }

    void addPointAtomic(UUID uuid, String tournamentId, long point) {
        try {
            runIncrement(uuid, tournamentId, point, true);
        } catch (PersistenceException ex) {
            runIncrement(uuid, tournamentId, point, false);
        }
    }

    private void runIncrement(UUID uuid, String tournamentId, long point, boolean insertIfMissing) {
        try (Session session = sessionFactory.openSession()) {
            Transaction tx = session.beginTransaction();
            try {
                int updated = incrementExisting(session, uuid, tournamentId, point);
                if (updated == 0) {
                    if (!insertIfMissing) {
                        throw new IllegalStateException("Score row missing after concurrent insert for " + uuid + " in " + tournamentId);
                    }
                    session.persist(new TournamentValue(tournamentId, uuid, point));
                }
                tx.commit();
            } catch (RuntimeException ex) {
                if (tx.isActive()) tx.rollback();
                throw ex;
            }
        }
    }

    private int incrementExisting(Session session, UUID uuid, String tournamentId, long point) {
        return session.createMutationQuery(TournamentScores.incrementUpdateHql())
            .setParameter("point", point)
            .setParameter("uuid", uuid)
            .setParameter("tournamentId", tournamentId)
            .executeUpdate();
    }

    public long getPoint(UUID uuid, Tournament tournament) {
        try (Session session = sessionFactory.openSession()) {
            TournamentValue existing = findByPlayerAndTournament(session, uuid, tournament.getIdentifier());
            return TournamentScores.storedScore(existing == null ? null : existing.getValue());
        }
    }

    public void registerToTournament(UUID uuid, Tournament tournament) {
        executor.submit(() -> {
            try (Session session = sessionFactory.openSession()) {
                Transaction tx = session.beginTransaction();

                String tournamentId = tournament.getIdentifier();
                TournamentValue existing = findByPlayerAndTournament(session, uuid, tournamentId);

                if (existing == null) {
                    session.persist(new TournamentValue(tournamentId, uuid, 0L));
                }

                tx.commit();
            }
        });
    }

    public void deleteFromTournament(UUID uuid, Tournament tournament) {
        executor.submit(() -> {
            try (Session session = sessionFactory.openSession()) {
                Transaction tx = session.beginTransaction();

                session.createQuery("DELETE FROM TournamentValue t WHERE t.uuid = :uuid AND t.tournamentId = :tournamentId")
                    .setParameter("uuid", uuid)
                    .setParameter("tournamentId", tournament.getIdentifier())
                    .executeUpdate();

                tx.commit();
            }
        });
    }

    public void reloadLeaderboard(Tournament tournament) {
        executor.submit(getReloadTournamentRunnable(tournament));
    }

    public Runnable getReloadTournamentRunnable(Tournament tournament) {
        return () -> {
            try (Session session = sessionFactory.openSession()) {
                TournamentLeaderboard leaderboard = tournament.getLeaderboard();

                List<TournamentValue> results = session.createQuery(
                        "SELECT t FROM TournamentValue t WHERE t.tournamentId = :tournamentId ORDER BY t.value DESC",
                        TournamentValue.class)
                    .setParameter("tournamentId", tournament.getIdentifier())
                    .getResultList();

                TournamentScores.replaceLeaderboard(
                    leaderboard.getLeaderboard(),
                    results,
                    (board, value, pos) -> leaderboard.setPosition(value, pos));
            }
        };
    }

    public void clearTournament(Tournament tournament) {
        executor.submit(() -> {
            try (Session session = sessionFactory.openSession()) {
                Transaction tx = session.beginTransaction();

                session.createQuery("DELETE FROM TournamentValue t WHERE t.tournamentId = :tournamentId")
                    .setParameter("tournamentId", tournament.getIdentifier())
                    .executeUpdate();

                tx.commit();
            }
        });
    }

    private TournamentValue findByPlayerAndTournament(Session session, UUID uuid, String tournamentId) {
        return session.createQuery(
                "SELECT t FROM TournamentValue t WHERE t.uuid = :uuid AND t.tournamentId = :tournamentId",
                TournamentValue.class)
            .setParameter("uuid", uuid)
            .setParameter("tournamentId", tournamentId)
            .setMaxResults(1)
            .uniqueResult();
    }
}