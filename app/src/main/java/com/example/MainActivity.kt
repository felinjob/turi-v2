package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.GenomeChronicleScreen
import com.example.ui.MarkovPresenceScreen
import com.example.ui.MyceliumScreen
import com.example.ui.SplashCatchUpScreen
import com.example.ui.TerrarioScreen
import com.example.ui.TuriBootState
import com.example.ui.TuriTab
import com.example.ui.TuriViewModel
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.BorderRaw
import com.example.ui.theme.CyanBio
import com.example.ui.theme.NeonFailure
import com.example.ui.theme.PanelConcrete
import com.example.ui.theme.SubstrateDark
import com.example.ui.theme.TextMutedRaw
import com.example.ui.theme.TuriTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            TuriTheme {
                TuriAppRoot()
            }
        }
    }
}

@Composable
fun TuriAppRoot(vm: TuriViewModel = viewModel()) {
    val bootState by vm.bootState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val renderTick by vm.renderTick.collectAsStateWithLifecycle()
    val sensorsEnabled by vm.sensorsEnabled.collectAsStateWithLifecycle()
    val lastSavedEpochMs by vm.lastSavedEpochMs.collectAsStateWithLifecycle()
    val journalCount by vm.journalCount.collectAsStateWithLifecycle()
    val chronicle by vm.chronicle.collectAsStateWithLifecycle()
    val scars by vm.scars.collectAsStateWithLifecycle()

    // Hook lifecycle strictly for sensors & flash-safe Room snapshots (onPause/onStop)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> vm.onAppPausedOrStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 60 fps continuous render clock for smooth procedural organism & AGSL shader animation
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - startNanos) / 1_000_000_000f)
            }
        }
    }

    // Back gesture on secondary tabs returns cleanly to the primary Mirror/Terrário view
    BackHandler(enabled = bootState == TuriBootState.Running && selectedTab != TuriTab.MIRROR) {
        vm.selectTab(TuriTab.MIRROR)
    }

    if (bootState != TuriBootState.Running) {
        SplashCatchUpScreen(
            bootState = bootState,
            timeSec = timeSec,
            onContinue = { vm.acknowledgeCatchUp() }
        )
        return
    }

    // Read current pre-allocated RenderFrame lock-free (renderTick triggers recomposition)
    val frame = remember(renderTick) { vm.currentRenderFrame() }
    val isDistressed = frame.isCatatonic || frame.cortisol > 0.62f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .statusBarsPadding()
    ) {
        val isExpanded = maxWidth >= 700.dp

        if (isExpanded) {
            // Canonical Adaptive Layout for tablets / foldables: NavigationRail + Dual-Pane!
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = SubstrateDark,
                    modifier = Modifier
                        .fillMaxHeight()
                        .navigationBarsPadding()
                ) {
                    TuriNavItems().forEach { item ->
                        NavigationRailItem(
                            selected = selectedTab == item.tab,
                            onClick = { vm.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = if (isDistressed) NeonFailure else CyanBio,
                                selectedTextColor = if (isDistressed) NeonFailure else CyanBio,
                                unselectedIconColor = TextMutedRaw,
                                unselectedTextColor = TextMutedRaw,
                                indicatorColor = PanelConcrete
                            ),
                            modifier = Modifier.testTag("nav_rail_${item.tab.name.lowercase()}")
                        )
                    }
                }

                // Dual-pane: Mirror always visible on left + active lab/telemetry pane on right
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .navigationBarsPadding()
                ) {
                    TerrarioScreen(
                        frame = frame,
                        genomeId = vm.world.genomeId,
                        timeSec = timeSec,
                        onTouchWorld = vm::onTerrarioTouch,
                        onDropFood = vm::onDropFood,
                        onImpulseToy = vm::onImpulseToy,
                        onToggleSurface = vm::onToggleSurface,
                        onToggleSleep = vm::onToggleSleep,
                        onEmitAuditoryCue = vm::onEmitAuditoryCue,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(BorderRaw)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            TuriTab.MIRROR, TuriTab.MYCELIUM -> MyceliumScreen(
                                world = vm.world,
                                frame = frame,
                                timeSec = timeSec
                            )
                            TuriTab.MARKOV -> MarkovPresenceScreen(
                                frame = frame,
                                timeSec = timeSec,
                                sensorsEnabled = sensorsEnabled,
                                hasLightSensor = vm.hasLightSensor,
                                hasAccelSensor = vm.hasAccelSensor,
                                journalCount = journalCount,
                                lastSavedEpochMs = lastSavedEpochMs,
                                onToggleSensors = vm::onToggleSensors,
                                onSelectPresenceMode = vm::onSetPresenceMode
                            )
                            TuriTab.GENOME -> GenomeChronicleScreen(
                                world = vm.world,
                                frame = frame,
                                chronicle = chronicle,
                                scars = scars,
                                timeSec = timeSec
                            )
                        }
                    }
                }
            }
        } else {
            // Compact Portrait Handheld Layout with Raw Cyberfunk Bottom Navigation Bar
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        TuriTab.MIRROR -> TerrarioScreen(
                            frame = frame,
                            genomeId = vm.world.genomeId,
                            timeSec = timeSec,
                            onTouchWorld = vm::onTerrarioTouch,
                            onDropFood = vm::onDropFood,
                            onImpulseToy = vm::onImpulseToy,
                            onToggleSurface = vm::onToggleSurface,
                            onToggleSleep = vm::onToggleSleep,
                            onEmitAuditoryCue = vm::onEmitAuditoryCue
                        )
                        TuriTab.MYCELIUM -> MyceliumScreen(
                            world = vm.world,
                            frame = frame,
                            timeSec = timeSec
                        )
                        TuriTab.MARKOV -> MarkovPresenceScreen(
                            frame = frame,
                            timeSec = timeSec,
                            sensorsEnabled = sensorsEnabled,
                            hasLightSensor = vm.hasLightSensor,
                            hasAccelSensor = vm.hasAccelSensor,
                            journalCount = journalCount,
                            lastSavedEpochMs = lastSavedEpochMs,
                            onToggleSensors = vm::onToggleSensors,
                            onSelectPresenceMode = vm::onSetPresenceMode
                        )
                        TuriTab.GENOME -> GenomeChronicleScreen(
                            world = vm.world,
                            frame = frame,
                            chronicle = chronicle,
                            scars = scars,
                            timeSec = timeSec
                        )
                    }
                }

                // Custom Raw Bottom Bar respecting WindowInsets.navigationBars!
                TuriCyberBottomBar(
                    selectedTab = selectedTab,
                    isDistressed = isDistressed,
                    onSelect = vm::selectTab
                )
            }
        }
    }
}

private data class TuriNavItem(
    val tab: TuriTab,
    val label: String,
    val icon: ImageVector
)

@Composable
private fun TuriNavItems(): List<TuriNavItem> = listOf(
    TuriNavItem(TuriTab.MIRROR, stringResource(R.string.nav_mirror), Icons.Filled.Visibility),
    TuriNavItem(TuriTab.MYCELIUM, stringResource(R.string.nav_mycelium), Icons.Filled.Hub),
    TuriNavItem(TuriTab.MARKOV, stringResource(R.string.nav_markov), Icons.Filled.Sensors),
    TuriNavItem(TuriTab.GENOME, stringResource(R.string.nav_genome), Icons.Filled.Biotech)
)

@Composable
private fun TuriCyberBottomBar(
    selectedTab: TuriTab,
    isDistressed: Boolean,
    onSelect: (TuriTab) -> Unit
) {
    val activeAccent = if (isDistressed) NeonFailure else CyanBio
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SubstrateDark)
            .border(width = 1.dp, color = BorderRaw)
            .navigationBarsPadding()
            .height(60.dp)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TuriNavItems().forEach { item ->
            val selected = selectedTab == item.tab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .background(if (selected) activeAccent.copy(alpha = 0.14f) else SubstrateDark)
                    .border(
                        width = 1.dp,
                        color = if (selected) activeAccent else BorderRaw.copy(alpha = 0.35f)
                    )
                    .clickable { onSelect(item.tab) }
                    .testTag("nav_tab_${item.tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = if (selected) activeAccent else TextMutedRaw,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = item.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) activeAccent else TextMutedRaw,
                    maxLines = 1
                )
            }
        }
    }
}
