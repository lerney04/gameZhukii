package com.example.gamezhukii;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface AchievementDao {
    @Query("SELECT * FROM player_progress WHERE playerId = :playerId")
    PlayerProgressEntity getProgress(long playerId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveProgress(PlayerProgressEntity progress);

    @Query("SELECT * FROM achievement_unlocks WHERE playerId = :playerId ORDER BY unlockedAt")
    List<AchievementUnlockEntity> getUnlocks(long playerId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long unlock(AchievementUnlockEntity achievement);
}
