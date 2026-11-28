package com.example.gamezhukii;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {PlayerEntity.class, ScoreEntity.class, PlayerProgressEntity.class,
        AchievementUnlockEntity.class}, version = 3, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL(
                    "DELETE FROM scores WHERE id NOT IN (" +
                    "SELECT (SELECT candidate.id FROM scores AS candidate " +
                    "WHERE candidate.playerId = source.playerId " +
                    "ORDER BY candidate.points DESC, candidate.playedAt DESC LIMIT 1) " +
                    "FROM scores AS source GROUP BY source.playerId)"
            );
            database.execSQL("DROP INDEX IF EXISTS index_scores_playerId");
            database.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_scores_playerId ON scores(playerId)"
            );
        }
    };

    public abstract GameDao gameDao();
    public abstract AchievementDao achievementDao();

    // Existing players and best scores remain untouched during the course extension.
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS player_progress (" +
                    "playerId INTEGER NOT NULL PRIMARY KEY, hits INTEGER NOT NULL, " +
                    "rounds INTEGER NOT NULL, bestScore INTEGER NOT NULL, " +
                    "bonuses INTEGER NOT NULL, goldHits INTEGER NOT NULL, " +
                    "FOREIGN KEY(playerId) REFERENCES players(id) ON UPDATE NO ACTION ON DELETE CASCADE)");
            database.execSQL("CREATE TABLE IF NOT EXISTS achievement_unlocks (" +
                    "playerId INTEGER NOT NULL, achievementId TEXT NOT NULL, unlockedAt INTEGER NOT NULL, " +
                    "PRIMARY KEY(playerId, achievementId), " +
                    "FOREIGN KEY(playerId) REFERENCES players(id) ON UPDATE NO ACTION ON DELETE CASCADE)");
        }
    };

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            "bugs.db"
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build();
                }
            }
        }
        return instance;
    }
}
