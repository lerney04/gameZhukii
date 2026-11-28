package com.example.gamezhukii;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;

@Entity(tableName = "achievement_unlocks", primaryKeys = {"playerId", "achievementId"},
        foreignKeys = @ForeignKey(entity = PlayerEntity.class, parentColumns = "id",
                childColumns = "playerId", onDelete = ForeignKey.CASCADE))
public class AchievementUnlockEntity {
    public final long playerId;
    @NonNull public final String achievementId;
    public final long unlockedAt;

    public AchievementUnlockEntity(long playerId, @NonNull String achievementId, long unlockedAt) {
        this.playerId = playerId;
        this.achievementId = achievementId;
        this.unlockedAt = unlockedAt;
    }
}
