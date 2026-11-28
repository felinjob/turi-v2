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
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import com.example.ecs.TuriConstants
import com.example.ui.GenomeChronicleScreen
import com.example.ui.MarkovPresenceScreen
import com.example.ui.MyceliumScreen
import com.example.ui.SplashCatchUpScreen
import com.example.ui.TerrarioScreen
import com.example.ui.TuriBootState
import com.example.ui.TuriTab
import com.example.ui.TuriViewModel
import com.example.ui.theme.AbyssBlack
import com.example.ui.theme.AmberAtp
import com.example.ui.theme.BorderHairline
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
    val audioMuted by vm.audioMuted.collectAsStateWithLifecycle()
    val godModeVisible by vm.godModeVisible.collectAsStateWithLifecycle()
    val lastSavedEpochMs by vm.lastSavedEpochMs.collectAsStateWithLifecycle()
    val lastSavedSha256 by vm.lastSavedSha256.collectAsStateWithLifecycle()
    val journalCount by vm.journalCount.collectAsStateWithLifecycle()
    val lexicalEntries by vm.lexicalEntries.collectAsStateWithLifecycle()
    val chronicle by vm.chronicle.collectAsStateWithLifecycle()
    val scars by vm.scars.collectAsStateWithLifecycle()
    val narrativeClocks by vm.narrativeClocks.collectAsStateWithLifecycle()
    val activeHooks by vm.activeHooks.collectAsStateWithLifecycle()
    val taxonomyDiscoveries by vm.taxonomyDiscoveries.collectAsStateWithLifecycle()
    val memorialArchives by vm.memorialArchives.collectAsStateWithLifecycle()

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

    // Dynamic ADPF-aware render clock (60 fps nominal, 45 fps warm, 30 fps thermal throttle)
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNanos = withFrameNanos { it }
        var lastPublishNanos = startNanos
        while (true) {
            withFrameNanos { now ->
                val targetFps = vm.currentRenderFrame().targetFps.coerceIn(30, 60)
                val minIntervalNs = 1_000_000_000L / targetFps
                if (now - lastPublishNanos >= minIntervalNs) {
                    lastPublishNanos = now
                    timeSec = (now - startNanos) / 1_000_000_000f
                }
            }
        }
    }

    // Back gesture on secondary tabs returns cleanly to O Espelho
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

    // Read strictly primitive AtomicReference RenderFrame lock-free
    val frame = remember(renderTick) { vm.currentRenderFrame() }
    val genomeCrcHex = remember(vm.world.genomeId, frame.scarMask) { vm.genomeCrcHex() }
    val ringPtrs = remember(renderTick) { vm.sensoryRingBuffer.debugPointers() }
    val activeAccent = when (frame.iecAlertLevel) {
        TuriConstants.IEC_RED -> NeonFailure
        TuriConstants.IEC_AMBER -> AmberAtp
        else -> CyanBio
    }

    val toggleVigilAction = {
        val nextMode = if (frame.presenceMode == TuriConstants.PRESENCE_NONE) {
            TuriConstants.PRESENCE_CODING
        } else {
            TuriConstants.PRESENCE_NONE
        }
        vm.onSetPresenceMode(nextMode)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssBlack)
            .statusBarsPadding()
    ) {
        val isExpanded = maxWidth >= 700.dp

        if (isExpanded) {
            // Canonical Adaptive Dual-Pane Layout with NavigationRail for tablets / foldables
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
                            icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                            label = { Text(text = item.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = activeAccent,
                                selectedTextColor = activeAccent,
                                unselectedIconColor = TextMutedRaw,
                                unselectedTextColor = TextMutedRaw,
                                indicatorColor = PanelConcrete
                            ),
                            modifier = Modifier.testTag("nav_rail_${item.tab.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .navigationBarsPadding()
                ) {
                    TerrarioScreen(
                        frame = frame,
                        genomeId = vm.world.genomeId,
                        genomeCrcHex = genomeCrcHex,
                        lastSavedSha256 = lastSavedSha256,
                        ringBufferDebugPtrs = ringPtrs,
                        audioMuted = audioMuted,
                        godModeVisible = godModeVisible,
                        timeSec = timeSec,
                        onTitleTapped = vm::onOrganismTitleTapped,
                        onDismissGodMode = vm::dismissGodMode,
                        onToggleAudioMuted = vm::onToggleAudioMuted,
                        onTouchStill = vm::onTerrarioTouchStill,
                        onTouchPet = vm::onTerrarioTouchPet,
                        onTouchJab = vm::onTerrarioTouchJab,
                        onDropFood = vm::onDropFood,
                        onImpulseToy = vm::onImpulseToy,
                        onToggleSurface = vm::onToggleSurface,
                        onToggleSleep = vm::onToggleSleep,
                        onToggleVigil = toggleVigilAction,
                        onEmitAuditoryCue = vm::onEmitAuditoryCue,
                        onHatchNewLineage = vm::onHatchNewLineageAfterMemorial,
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
                                frame = frame,
                                lexicalEntries = lexicalEntries,
                                timeSec = timeSec
                            )
                            TuriTab.MARKOV -> MarkovPresenceScreen(
                                frame = frame,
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
                                genomeCrcHex = genomeCrcHex,
                                chronicle = chronicle,
                                scars = scars,
                                clocks = narrativeClocks,
                                activeHooks = activeHooks,
                                taxonomyDiscoveries = taxonomyDiscoveries,
                                memorialArchives = memorialArchives,
                                onResolveHookChoice = vm::onResolveHookChoice
                            )
                        }
                    }
                }
            }
        } else {
            // Compact Portrait Handheld Layout with Clean Clinical Bottom Bar
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        TuriTab.MIRROR -> TerrarioScreen(
                            frame = frame,
                            genomeId = vm.world.genomeId,
                            genomeCrcHex = genomeCrcHex,
                            lastSavedSha256 = lastSavedSha256,
                            ringBufferDebugPtrs = ringPtrs,
                            audioMuted = audioMuted,
                            godModeVisible = godModeVisible,
                            timeSec = timeSec,
                            onTitleTapped = vm::onOrganismTitleTapped,
                            onDismissGodMode = vm::dismissGodMode,
                            onToggleAudioMuted = vm::onToggleAudioMuted,
                            onTouchStill = vm::onTerrarioTouchStill,
                            onTouchPet = vm::onTerrarioTouchPet,
                            onTouchJab = vm::onTerrarioTouchJab,
                            onDropFood = vm::onDropFood,
                            onImpulseToy = vm::onImpulseToy,
                            onToggleSurface = vm::onToggleSurface,
                            onToggleSleep = vm::onToggleSleep,
                            onToggleVigil = toggleVigilAction,
                            onEmitAuditoryCue = vm::onEmitAuditoryCue,
                            onHatchNewLineage = vm::onHatchNewLineageAfterMemorial
                        )
                        TuriTab.MYCELIUM -> MyceliumScreen(
                            frame = frame,
                            lexicalEntries = lexicalEntries,
                            timeSec = timeSec
                        )
                        TuriTab.MARKOV -> MarkovPresenceScreen(
                            frame = frame,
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
                            genomeCrcHex = genomeCrcHex,
                            chronicle = chronicle,
                            scars = scars,
                            clocks = narrativeClocks,
                            activeHooks = activeHooks,
                            taxonomyDiscoveries = taxonomyDiscoveries,
                            memorialArchives = memorialArchives,
                            onResolveHookChoice = vm::onResolveHookChoice
                        )
                    }
                }

                TuriClinicalBottomBar(
                    selectedTab = selectedTab,
                    activeAccent = activeAccent,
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
    TuriNavItem(TuriTab.GENOME, stringResource(R.string.nav_genome), Icons.AutoMirrored.Filled.MenuBook)
)

@Composable
private fun TuriClinicalBottomBar(
    selectedTab: TuriTab,
    activeAccent: androidx.compose.ui.graphics.Color,
    onSelect: (TuriTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SubstrateDark)
            .border(width = 1.dp, color = BorderHairline)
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
                    .background(if (selected) activeAccent.copy(alpha = 0.12f) else SubstrateDark)
                    .border(
                        width = 1.dp,
                        color = if (selected) activeAccent.copy(alpha = 0.75f) else BorderHairline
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
