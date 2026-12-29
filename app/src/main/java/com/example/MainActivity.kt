package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.data.ActiveOverlay
import com.example.game.data.ScreenMode
import com.example.game.ui.ChapterBriefingOverlay
import com.example.game.ui.DeadZoneGlSurface
import com.example.game.ui.EndRunScreen
import com.example.game.ui.EndingChoiceOverlay
import com.example.game.ui.GameHudScreen
import com.example.game.ui.InventoryArmoryOverlay
import com.example.game.ui.MainMenuScreen
import com.example.game.ui.PauseOverlay
import com.example.game.ui.SettingsOverlay
import com.example.game.ui.WorldMapOverlay
import com.example.game.viewmodel.GameViewModel
import com.example.ui.theme.DeadZoneTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            DeadZoneTheme {
                val screenMode by gameViewModel.screenMode.collectAsStateWithLifecycle()
                val overlay by gameViewModel.activeOverlay.collectAsStateWithLifecycle()
                val settings by gameViewModel.settings.collectAsStateWithLifecycle()
                val hasSave by gameViewModel.hasSave.collectAsStateWithLifecycle()
                val hud by gameViewModel.hudState.collectAsStateWithLifecycle()

                BackHandler(enabled = screenMode == ScreenMode.PLAYING || overlay != ActiveOverlay.NONE) {
                    gameViewModel.handleBackPress()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Always keep the live 3D open-world GL surface running cleanly when playing
                    if (screenMode == ScreenMode.PLAYING) {
                        DeadZoneGlSurface(
                            renderer = gameViewModel.renderer,
                            modifier = Modifier.fillMaxSize()
                        )
                        GameHudScreen(
                            hud = hud,
                            sim = gameViewModel.simulation,
                            showPerfMonitor = settings.showPerfMonitor,
                            onOpenOverlay = { gameViewModel.openOverlay(it) }
                        )
                    } else if (screenMode == ScreenMode.MENU) {
                        MainMenuScreen(
                            hasSave = hasSave,
                            onNewGame = { gameViewModel.startNewGame() },
                            onContinue = { gameViewModel.continueGame() },
                            onOpenSettings = { gameViewModel.openOverlay(ActiveOverlay.SETTINGS) },
                            onExit = { finish() }
                        )
                    } else if (screenMode == ScreenMode.GAME_OVER) {
                        EndRunScreen(
                            isVictory = false,
                            hud = hud,
                            onRestart = { gameViewModel.startNewGame() },
                            onMenu = { gameViewModel.returnToMenu() }
                        )
                    } else if (screenMode == ScreenMode.VICTORY) {
                        EndRunScreen(
                            isVictory = true,
                            hud = hud,
                            onRestart = { gameViewModel.startNewGame() },
                            onMenu = { gameViewModel.returnToMenu() }
                        )
                    }

                    // Active modal overlays
                    when (overlay) {
                        ActiveOverlay.CHAPTER_BRIEFING -> ChapterBriefingOverlay(
                            chapterIndex = hud.chapterIndex,
                            onDeploy = { gameViewModel.dismissBriefingAndResume() }
                        )
                        ActiveOverlay.MAP -> WorldMapOverlay(
                            hud = hud,
                            onFastTravel = { regionId ->
                                gameViewModel.simulation.fastTravelToRegion(regionId)
                                gameViewModel.closeOverlay()
                            },
                            onClose = { gameViewModel.closeOverlay() }
                        )
                        ActiveOverlay.INVENTORY -> InventoryArmoryOverlay(
                            hud = hud,
                            onEquipWeapon = { gameViewModel.simulation.switchWeapon(it) },
                            onUpgradeWeapon = { gameViewModel.simulation.upgradeWeapon(it) },
                            onUnlockWeapon = { id, cost -> gameViewModel.simulation.unlockWeaponWithScrap(id, cost) },
                            onCraft = { gameViewModel.simulation.craftItem(it) },
                            onUseMedkit = { gameViewModel.simulation.useMedkit() },
                            onUseRation = { gameViewModel.simulation.useRation() },
                            onUseWater = { gameViewModel.simulation.useWater() },
                            onClose = { gameViewModel.closeOverlay() }
                        )
                        ActiveOverlay.SETTINGS -> SettingsOverlay(
                            settings = settings,
                            onUpdatePreset = { gameViewModel.setGraphicsPreset(it) },
                            onUpdateSettings = { gameViewModel.updateSettings(it) },
                            onClose = { gameViewModel.closeOverlay() }
                        )
                        ActiveOverlay.PAUSE -> PauseOverlay(
                            hud = hud,
                            onResume = { gameViewModel.closeOverlay() },
                            onOpenSettings = { gameViewModel.openOverlay(ActiveOverlay.SETTINGS) },
                            onSave = {
                                gameViewModel.saveProgress()
                                gameViewModel.closeOverlay()
                            },
                            onTriggerHorde = {
                                gameViewModel.simulation.triggerHorde(22)
                                gameViewModel.closeOverlay()
                            },
                            onMainMenu = { gameViewModel.returnToMenu() }
                        )
                        ActiveOverlay.ENDING_CHOICE -> EndingChoiceOverlay(
                            onChoose = { broadcast -> gameViewModel.chooseEnding(broadcast) }
                        )
                        ActiveOverlay.NONE -> {}
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.simulation.inputFiring = false
        if (gameViewModel.screenMode.value == ScreenMode.PLAYING) {
            gameViewModel.saveProgress()
        }
    }
}
