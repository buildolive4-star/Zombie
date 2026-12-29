package com.example.game.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundEngine
import com.example.game.data.ActiveOverlay
import com.example.game.data.GameHudState
import com.example.game.data.GameSettings
import com.example.game.data.GraphicsPreset
import com.example.game.data.SaveManager
import com.example.game.data.ScreenMode
import com.example.game.engine.DeadZoneRenderer
import com.example.game.engine.GameSimulation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val saveManager = SaveManager(application)
    val soundEngine = SoundEngine()
    val simulation = GameSimulation(soundEngine)
    val renderer = DeadZoneRenderer(application, simulation)

    private val _screenMode = MutableStateFlow(ScreenMode.MENU)
    val screenMode: StateFlow<ScreenMode> = _screenMode.asStateFlow()

    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    val activeOverlay: StateFlow<ActiveOverlay> = _activeOverlay.asStateFlow()

    private val _settings = MutableStateFlow(saveManager.loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _hasSave = MutableStateFlow(saveManager.hasSave())
    val hasSave: StateFlow<Boolean> = _hasSave.asStateFlow()

    private val _hudState = MutableStateFlow(GameHudState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    init {
        applySettingsToEngine(_settings.value)
        // Sync HUD state smoothly from simulation loop at ~16Hz without allocating in GL thread
        viewModelScope.launch {
            while (isActive) {
                if (_screenMode.value == ScreenMode.PLAYING) {
                    val snap = simulation.hudSnapshot
                    _hudState.value = snap
                    if (simulation.playerDead) {
                        _screenMode.value = ScreenMode.GAME_OVER
                        simulation.inputPaused = true
                    } else if (simulation.gameVictoryEvent) {
                        simulation.gameVictoryEvent = false
                        simulation.inputPaused = true
                        _activeOverlay.value = ActiveOverlay.ENDING_CHOICE
                    } else if (simulation.chapterCompletedEvent) {
                        simulation.chapterCompletedEvent = false
                        saveProgress()
                    }
                }
                delay(62L)
            }
        }
    }

    private fun applySettingsToEngine(s: GameSettings) {
        simulation.settings = s
        soundEngine.sfxEnabled = s.sfxEnabled
        soundEngine.ambienceEnabled = s.ambienceEnabled
    }

    fun startNewGame() {
        simulation.startNewGame()
        simulation.inputPaused = true
        _screenMode.value = ScreenMode.PLAYING
        _activeOverlay.value = ActiveOverlay.CHAPTER_BRIEFING
        saveProgress()
        _hudState.value = simulation.hudSnapshot
    }

    fun continueGame() {
        val snap = saveManager.loadSave()
        if (snap.hasSave) {
            simulation.loadFromSave(snap)
        } else {
            simulation.startNewGame()
        }
        simulation.inputPaused = false
        _screenMode.value = ScreenMode.PLAYING
        _activeOverlay.value = ActiveOverlay.NONE
        _hudState.value = simulation.hudSnapshot
    }

    fun dismissBriefingAndResume() {
        _activeOverlay.value = ActiveOverlay.NONE
        simulation.inputPaused = false
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _activeOverlay.value = overlay
        simulation.inputPaused = overlay != ActiveOverlay.NONE || _screenMode.value != ScreenMode.PLAYING
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.NONE
        if (_screenMode.value == ScreenMode.PLAYING) {
            simulation.inputPaused = false
        }
    }

    fun returnToMenu() {
        saveProgress()
        simulation.inputPaused = true
        simulation.inputFiring = false
        _activeOverlay.value = ActiveOverlay.NONE
        _screenMode.value = ScreenMode.MENU
    }

    fun saveProgress() {
        saveManager.writeSave(simulation.createSaveSnapshot())
        _hasSave.value = true
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        saveManager.saveSettings(updated)
        applySettingsToEngine(updated)
    }

    fun setGraphicsPreset(preset: GraphicsPreset) {
        updateSettings { it.copy(graphicsPreset = preset) }
    }

    fun chooseEnding(broadcastCure: Boolean) {
        val endingTitle = if (broadcastCure) "DAWN OF THE REMNANT" else "SCORCHED QUARANTINE"
        val endingSummary = if (broadcastCure) {
            "You broadcast Dr. Reyes's cure telemetry from the Lab tower. Survivor settlements across the valley rally as the storm breaks."
        } else {
            "You sealed the vault and triggered the thermal purge. The Dead Zone burns clean, leaving your family's signal fading into dawn."
        }
        _hudState.value = _hudState.value.copy(endingTitle = endingTitle, endingSummary = endingSummary)
        _activeOverlay.value = ActiveOverlay.NONE
        _screenMode.value = ScreenMode.VICTORY
        saveManager.clearSave()
        _hasSave.value = false
    }

    fun handleBackPress(): Boolean {
        return when {
            _activeOverlay.value != ActiveOverlay.NONE && _activeOverlay.value != ActiveOverlay.ENDING_CHOICE -> {
                closeOverlay(); true
            }
            _screenMode.value == ScreenMode.PLAYING -> {
                openOverlay(ActiveOverlay.PAUSE); true
            }
            else -> false
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.shutdown()
    }
}
