package com.example.gamezhukii

import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.androidx.viewmodel.ext.android.getViewModel

/** Runs against a real Activity; recreate follows the same retention path as rotation. */
@RunWith(AndroidJUnit4::class)
class GameRotationTest {
    @Test fun activityRecreationKeepsRunningRoundAndBindsNewView() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.gameView)).check(matches(isDisplayed()))
            lateinit var original: GameViewModel
            lateinit var originalEngine: GameEngine
            var score = 0
            var remaining = 0
            scenario.onActivity { activity ->
                original = activity.getViewModel()
                original.activePlayer = PlayerEntity(12345, "Rotation test", "", 1, 2, "", "")
                activity.findViewById<GameView>(R.id.gameView).start(GameConfig(1f, 3, 15, 90))
                original.tap(0f, 0f)
                original.update(15f)
                original.collectBonus()
                originalEngine = original.engine!!
                score = originalEngine.score
                remaining = originalEngine.stats().remainingSeconds
                assertTrue(originalEngine.tiltEnabled)
            }
            repeat(2) {
                scenario.recreate()
                onView(withId(R.id.gameView)).check(matches(isDisplayed()))
                scenario.onActivity { activity ->
                    val retained = activity.getViewModel<GameViewModel>()
                    assertSame(original, retained)
                    assertSame(originalEngine, retained.engine)
                    assertEquals(score, retained.engine!!.score)
                    assertTrue(retained.running)
                    assertTrue(retained.engine!!.stats().remainingSeconds <= remaining)
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.startGameButton).visibility)
                    assertEquals(
                        activity.getString(R.string.score_value, score),
                        activity.findViewById<TextView>(R.id.gameScore).text.toString()
                    )
                }
            }
        }
    }
}
