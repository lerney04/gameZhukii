package com.example.gamezhukii

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Button
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ListView
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.view.View
import android.webkit.WebView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.tabs.TabLayout
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayoutMediator
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.android.ext.android.inject

class MainActivity : AppCompatActivity() {
    private var selectedBirthDate: Calendar? = null
    private val database: AppDatabase by inject()
    private val gameModel: GameViewModel by viewModel()
    private val databaseExecutor = Executors.newSingleThreadExecutor()
    private var savedPlayers: List<PlayerEntity> = emptyList()
    private var activePlayer: PlayerEntity?
        get() = gameModel.activePlayer
        set(value) { gameModel.activePlayer = value }
    private var loadedRecords: List<RecordEntry> = emptyList()
    private var restoredPlayerId: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        restoredPlayerId = savedInstanceState
            ?.getLong(ACTIVE_PLAYER_ID_KEY, NO_PLAYER)
            ?.takeIf { it != NO_PLAYER }
        val savedDate = savedInstanceState?.getLong(BIRTH_DATE_KEY, NO_DATE) ?: NO_DATE
        selectedBirthDate = Calendar.getInstance().apply {
            if (savedDate != NO_DATE) {
                timeInMillis = savedDate
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupTabs()

        val pager = findViewById<ViewPager2>(R.id.mainPager)
        pager.post {
            setupGame()
            setupRules()
            setupAuthors()
            setupGameSettings()
            setupPlayerSelection()
            setupRecords()
            setupAchievements()

            val difficultyValue = findViewById<TextView>(R.id.difficultyValue)
            val difficultyLevels = resources.getStringArray(R.array.difficulty_levels)
            updateBirthDateButton()
            findViewById<Button>(R.id.birthDateButton).setOnClickListener {
                showBirthDatePicker()
            }
            findViewById<SeekBar>(R.id.difficultySeekBar).setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        difficultyValue.text = difficultyLevels[progress]
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                    override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                }
            )

            findViewById<Button>(R.id.registerButton).setOnClickListener {
                registerPlayer()
            }
        }
    }

    private fun setupTabs() {
        val tabs = findViewById<TabLayout>(R.id.mainTabs)
        val pager = findViewById<ViewPager2>(R.id.mainPager)

        val layouts = listOf(
            R.layout.tab_game,
            R.layout.tab_registration,
            R.layout.tab_records,
            R.layout.tab_achievements,
            R.layout.tab_rules,
            R.layout.tab_authors,
            R.layout.tab_settings
        )
        pager.adapter = TabsPagerAdapter(layouts)
        pager.offscreenPageLimit = layouts.size
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (position == 3) gameModel.reloadAchievements()
            }
        })

        TabLayoutMediator(tabs, pager) { tab, position ->
            tab.setText(
                when (position) {
                    0 -> R.string.tab_game
                    1 -> R.string.tab_registration
                    2 -> R.string.tab_records
                    3 -> R.string.tab_achievements
                    4 -> R.string.tab_rules
                    5 -> R.string.tab_authors
                    else -> R.string.tab_settings
                }
            )
        }.attach()
    }

    private fun setupGame() {
        val gameView = findViewById<GameView>(R.id.gameView)
        val goldText = findViewById<TextView>(R.id.goldQuoteText)
        val showQuote: (GoldQuote?) -> Unit = { quote ->
            goldText.text = if (quote == null) getString(R.string.gold_game_unavailable)
            else getString(R.string.gold_game_status, quote.rublesPerGram, quote.date, quote.reward)
        }
        gameModel.quote.observe(this, showQuote)
        val scoreView = findViewById<TextView>(R.id.gameScore)
        val timeView = findViewById<TextView>(R.id.gameTime)
        val startButton = findViewById<Button>(R.id.startGameButton)
        val resultPanel = findViewById<View>(R.id.gameResultPanel)
        val resultText = findViewById<TextView>(R.id.gameResultText)
        val restartButton = findViewById<Button>(R.id.restartGameButton)

        updateGameAccess()

        gameView.onStatsChanged = { stats ->
            scoreView.text = getString(R.string.score_value, stats.score)
            timeView.text = getString(R.string.time_value, stats.remainingSeconds)
        }
        gameView.onRoundFinished = { stats ->
            resultText.text = getString(
                R.string.game_result,
                stats.score,
                stats.hits,
                stats.misses,
                stats.accuracy
            )
            resultPanel.visibility = View.VISIBLE
        }
        startButton.setOnClickListener {
            if (activePlayer == null) return@setOnClickListener
            val preferences = getSharedPreferences(SETTINGS_NAME, MODE_PRIVATE)
            gameView.start(
                GameConfig(
                    speedMultiplier = 0.6f + preferences.getInt(SPEED_KEY, 2) * 0.25f,
                    maxBugs = preferences.getInt(COCKROACHES_KEY, 4) + 1,
                    bonusIntervalSeconds = (preferences.getInt(BONUS_INTERVAL_KEY, 2) + 1) * 5,
                    roundDurationSeconds =
                        (preferences.getInt(ROUND_DURATION_KEY, 2).coerceIn(0, 5) + 1) * 15
                )
            )
            startButton.visibility = View.GONE
            resultPanel.visibility = View.GONE
        }
        restartButton.setOnClickListener { startButton.performClick() }
        gameView.bind(gameModel)
        startButton.visibility = if (gameModel.engine == null) View.VISIBLE else View.GONE
        resultPanel.visibility = View.GONE
        gameModel.engine?.takeIf { it.isFinished }?.stats()?.let { stats ->
            gameView.onRoundFinished?.invoke(stats)
        }
        gameModel.saveError.observe(this) { error ->
            if (error != null) Toast.makeText(this, R.string.score_save_failed, Toast.LENGTH_LONG).show()
        }

    }

    private fun setupRules() {
        findViewById<WebView>(R.id.rulesWebView).apply {
            settings.javaScriptEnabled = false
            loadUrl("file:///android_res/raw/game_rules.html")
        }
    }

    private fun setupAuthors() {
        val authors = listOf(
            Author(getString(R.string.author_polkovnikov), R.drawable.author_polkovnikov),
            Author(getString(R.string.author_shatokhin), R.drawable.author_shatokhin)
        )
        findViewById<ListView>(R.id.authorsList).adapter = AuthorAdapter(this, authors)
    }

    private fun setupGameSettings() {
        val preferences = getSharedPreferences(SETTINGS_NAME, MODE_PRIVATE)
        bindSetting(
            R.id.gameSpeedSeekBar,
            R.id.gameSpeedValue,
            SPEED_KEY,
            preferences.getInt(SPEED_KEY, 2)
        ) { progress -> getString(R.string.level_value, progress + 1) }
        bindSetting(
            R.id.maxCockroachesSeekBar,
            R.id.maxCockroachesValue,
            COCKROACHES_KEY,
            preferences.getInt(COCKROACHES_KEY, 4)
        ) { progress -> getString(R.string.count_value, progress + 1) }
        bindSetting(
            R.id.bonusIntervalSeekBar,
            R.id.bonusIntervalValue,
            BONUS_INTERVAL_KEY,
            preferences.getInt(BONUS_INTERVAL_KEY, 2)
        ) { progress -> getString(R.string.seconds_value, (progress + 1) * 5) }
        bindSetting(
            R.id.roundDurationSeekBar,
            R.id.roundDurationValue,
            ROUND_DURATION_KEY,
            preferences.getInt(ROUND_DURATION_KEY, 2).coerceIn(0, 5)
        ) { progress -> getString(R.string.seconds_value, (progress + 1) * 15) }
    }

    private fun setupPlayerSelection() {
        findViewById<Button>(R.id.selectPlayerButton).setOnClickListener {
            val position = findViewById<Spinner>(R.id.savedPlayerSpinner).selectedItemPosition
            savedPlayers.getOrNull(position)?.let { player ->
                selectPlayer(player)
                displayPlayer(player)
                Toast.makeText(
                    this,
                    getString(R.string.player_selected, player.fullName),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        reloadPlayers(activePlayer?.id ?: restoredPlayerId)
    }

    private fun setupAchievements() {
        val playerText = findViewById<TextView>(R.id.achievementPlayer)
        val summary = findViewById<TextView>(R.id.achievementSummary)
        val list = findViewById<ListView>(R.id.achievementsList)
        fun render() {
            val player = activePlayer
            val collection = gameModel.achievementCollection.value?.takeIf { it.playerId == player?.id }
            playerText.text = if (player == null) getString(R.string.achievements_no_player)
                else getString(R.string.active_player, player.fullName)
            summary.text = when {
                player == null -> getString(R.string.achievements_select_player)
                gameModel.achievementError.value == true -> getString(R.string.achievements_error)
                collection == null -> getString(R.string.achievements_loading)
                else -> getString(R.string.achievements_summary, collection.unlockedAt.size, Achievement.entries.size)
            }
            list.visibility = if (collection == null) View.GONE else View.VISIBLE
            if (collection != null) list.adapter = AchievementAdapter(collection)
        }
        gameModel.achievementCollection.observe(this) { render() }
        gameModel.achievementError.observe(this) { render() }
        gameModel.achievementNotices.observe(this) { notices ->
            if (notices.isNotEmpty()) {
                val message = notices.joinToString("\n") { notice ->
                    getString(R.string.achievement_received, notice.playerName,
                        notice.achievements.joinToString(", ") { getString(it.title) })
                }
                gameModel.consumeAchievementNotices()
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
        render()
    }

    private fun setupRecords() {
        val difficultyNames = listOf(getString(R.string.all_difficulties)) +
            resources.getStringArray(R.array.difficulty_levels)
        findViewById<Spinner>(R.id.recordsDifficultySpinner).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                difficultyNames
            )
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    displayRecords(position.takeIf { it > 0 })
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
        gameModel.recordsVersion.observe(this) { reloadRecords() }
    }

    private fun reloadRecords() {
        databaseExecutor.execute {
            val records = database.gameDao().records
            runOnUiThread {
                loadedRecords = records
                val selectedDifficulty = findViewById<Spinner>(R.id.recordsDifficultySpinner)
                    .selectedItemPosition
                    .takeIf { it > 0 }
                displayRecords(selectedDifficulty)
            }
        }
    }

    private fun displayRecords(difficulty: Int?) {
        val difficultyLevels = resources.getStringArray(R.array.difficulty_levels)
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val rows = loadedRecords
            .filter { difficulty == null || it.difficulty == difficulty }
            .map { record ->
                val difficultyName = difficultyLevels.getOrElse(record.difficulty - 1) {
                    record.difficulty.toString()
                }
                getString(
                    R.string.record_item,
                    record.playerName,
                    record.points,
                    difficultyName,
                    dateFormat.format(Date(record.playedAt))
                )
            }
        findViewById<ListView>(R.id.recordsList).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_list_item_1,
                rows
            )
            visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<TextView>(R.id.recordsEmpty).visibility =
            if (rows.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun reloadPlayers(selectedPlayerId: Long? = null) {
        databaseExecutor.execute {
            val players = database.gameDao().players
            runOnUiThread {
                savedPlayers = players
                val names = if (players.isEmpty()) {
                    listOf(getString(R.string.no_registered_players))
                } else {
                    players.map { it.fullName }
                }
                findViewById<Spinner>(R.id.savedPlayerSpinner).adapter =
                    ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
                findViewById<Button>(R.id.selectPlayerButton).isEnabled = players.isNotEmpty()

                val selectedIndex = players.indexOfFirst { it.id == selectedPlayerId }
                if (selectedIndex >= 0) {
                    findViewById<Spinner>(R.id.savedPlayerSpinner).setSelection(selectedIndex)
                    selectPlayer(players[selectedIndex])
                }
            }
        }
    }

    private fun selectPlayer(player: PlayerEntity) {
        activePlayer = player
        restoredPlayerId = player.id
        updateGameAccess()
    }

    private fun updateGameAccess() {
        val player = activePlayer
        findViewById<Button>(R.id.startGameButton).isEnabled = player != null
        findViewById<TextView>(R.id.activePlayerText).text = if (player == null) {
            getString(R.string.select_player_before_game)
        } else {
            getString(R.string.active_player, player.fullName)
        }
    }

    private fun bindSetting(
        seekBarId: Int,
        valueId: Int,
        preferenceKey: String,
        initialProgress: Int,
        valueText: (Int) -> String
    ) {
        val valueView = findViewById<TextView>(valueId)
        findViewById<SeekBar>(seekBarId).apply {
            progress = initialProgress
            valueView.text = valueText(progress)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueView.text = valueText(progress)
                    if (fromUser) {
                        getSharedPreferences(SETTINGS_NAME, MODE_PRIVATE)
                            .edit()
                            .putInt(preferenceKey, progress)
                            .apply()
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(BIRTH_DATE_KEY, selectedBirthDate?.timeInMillis ?: NO_DATE)
        outState.putLong(ACTIVE_PLAYER_ID_KEY, activePlayer?.id ?: NO_PLAYER)
    }

    private fun showBirthDatePicker() {
        val initialDate = selectedBirthDate ?: return
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedBirthDate = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                updateBirthDateButton()
            },
            initialDate.get(Calendar.YEAR),
            initialDate.get(Calendar.MONTH),
            initialDate.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    private fun updateBirthDateButton() {
        val birthDate = selectedBirthDate ?: return
        findViewById<Button>(R.id.birthDateButton).text = getString(
            R.string.selected_birth_date,
            birthDate.get(Calendar.DAY_OF_MONTH),
            birthDate.get(Calendar.MONTH) + 1,
            birthDate.get(Calendar.YEAR)
        )
    }

    private fun registerPlayer() {
        val fullNameInput = findViewById<EditText>(R.id.fullNameInput)
        val fullName = fullNameInput.text.toString().trim()
        if (fullName.isEmpty()) {
            fullNameInput.error = getString(R.string.full_name_required)
            fullNameInput.requestFocus()
            return
        }

        val birthDate = selectedBirthDate ?: return

        val gender = if (
            findViewById<RadioGroup>(R.id.genderGroup).checkedRadioButtonId == R.id.maleRadioButton
        ) getString(R.string.male) else getString(R.string.female)
        val course = findViewById<Spinner>(R.id.courseSpinner).selectedItemPosition + 1
        val difficulty = findViewById<SeekBar>(R.id.difficultySeekBar).progress + 1
        val birthDateText = getString(
            R.string.selected_birth_date,
            birthDate.get(Calendar.DAY_OF_MONTH),
            birthDate.get(Calendar.MONTH) + 1,
            birthDate.get(Calendar.YEAR)
        )
        val zodiacSign = ZodiacCalculator.calculate(
            birthDate.get(Calendar.MONTH) + 1,
            birthDate.get(Calendar.DAY_OF_MONTH)
        )
        val player = Player(fullName, gender, course, difficulty, birthDateText, zodiacSign)
        val entity = PlayerEntity(
            0,
            player.fullName,
            player.gender,
            player.course,
            player.difficulty,
            player.birthDate,
            player.zodiacSign
        )
        databaseExecutor.execute {
            val insertedId = database.gameDao().insertPlayer(entity)
            val savedPlayer = if (insertedId > 0) {
                entity.apply { id = insertedId }
            } else {
                database.gameDao().findPlayerByName(fullName)
            }
            savedPlayer?.let {
                runOnUiThread {
                    displayPlayer(it)
                    reloadPlayers(it.id)
                }
            }
        }
    }

    private fun displayPlayer(player: PlayerEntity) {
        val difficultyName = resources.getStringArray(R.array.difficulty_levels)
            .getOrElse(player.difficulty - 1) { player.difficulty.toString() }
        findViewById<TextView>(R.id.resultText).apply {
            text = getString(
                R.string.player_result,
                player.fullName,
                player.gender,
                player.course,
                difficultyName,
                player.birthDate,
                player.zodiacSign
            )
            visibility = View.VISIBLE
        }
        findViewById<ImageView>(R.id.zodiacImage).setImageBitmap(zodiacBitmap(player.zodiacSign))
        findViewById<FrameLayout>(R.id.zodiacContainer).visibility = View.VISIBLE
    }

    private fun zodiacBitmap(sign: String): Bitmap {
        val index = when (sign) {
            "Овен" -> 0
            "Телец" -> 1
            "Близнецы" -> 2
            "Рак" -> 3
            "Лев" -> 4
            "Дева" -> 5
            "Весы" -> 6
            "Скорпион" -> 7
            "Стрелец" -> 8
            "Козерог" -> 9
            "Водолей" -> 10
            else -> 11
        }
        val sprite = BitmapFactory.decodeResource(resources, R.drawable.zodiac_symbols)
        val cellWidth = sprite.width / 3
        val cellHeight = sprite.height / 4
        return Bitmap.createBitmap(
            sprite,
            index % 3 * cellWidth,
            index / 3 * cellHeight,
            cellWidth,
            cellHeight
        )
    }

    override fun onDestroy() {
        databaseExecutor.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val BIRTH_DATE_KEY = "birth_date"
        const val ACTIVE_PLAYER_ID_KEY = "active_player_id"
        const val NO_DATE = -1L
        const val NO_PLAYER = -1L
        const val SETTINGS_NAME = "game_settings"
        const val SPEED_KEY = "game_speed"
        const val COCKROACHES_KEY = "max_cockroaches"
        const val BONUS_INTERVAL_KEY = "bonus_interval"
        const val ROUND_DURATION_KEY = "round_duration"
    }
}
