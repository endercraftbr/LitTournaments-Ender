package me.waterarchery.littournaments.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tournament_scores")
@IdClass(TournamentValueId.class)
public class TournamentValue {

    @Id
    @Column(name = "tournament_id", nullable = false)
    private String tournamentId;

    @Id
    @Column(name = "player", nullable = false)
    private UUID uuid;

    @Column(name = "score", nullable = false)
    private long value;

    @Transient
    private String name;

    public TournamentValue(String tournamentId, UUID uuid, long value) {
        this.tournamentId = tournamentId;
        this.uuid = uuid;
        this.value = value;
    }

    @Transient
    public String getName() {
        if (name == null) {
            try {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
                name = offlinePlayer.getName();
            } catch (Exception ignored) {
                // Use the UUID fallback below when the server cannot resolve the player.
            }
            if (name == null || name.isBlank()) name = uuid.toString().substring(0, 8);
        }

        return name;
    }
}
