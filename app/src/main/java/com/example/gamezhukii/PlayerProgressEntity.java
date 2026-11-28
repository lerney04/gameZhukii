package com.example.gamezhukii;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

@Entity(tableName = "player_progress", foreignKeys = @ForeignKey(
        entity = PlayerEntity.class, parentColumns = "id", childColumns = "playerId",
        onDelete = ForeignKey.CASCADE))
public class PlayerProgressEntity {
    @PrimaryKey public final long playerId;
    public final long hits;
    public final long rounds;
    public final long bestScore;
    public final long bonuses;
    public final long goldHits;

    public PlayerProgressEntity(long playerId, long hits, long rounds, long bestScore,
                                long bonuses, long goldHits) {
        this.playerId = playerId;
        this.hits = hits;
        this.rounds = rounds;
        this.bestScore = bestScore;
        this.bonuses = bonuses;
        this.goldHits = goldHits;
    }
}
