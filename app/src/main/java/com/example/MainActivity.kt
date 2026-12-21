package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AutoVariableButton
import com.example.ui.components.EngineControlsCard
import com.example.ui.components.HeroFrequencyCard
import com.example.ui.components.LogConsoleCard
import com.example.ui.components.RefreshRateGrid
import com.example.ui.components.SectionLabel
import com.example.ui.components.TopHeaderBar
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.SmartHzTheme
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningMuted
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SmartHzTheme {
                RefreshLockDashboard()
            }
        }
    }
}

@Composable
private fun RefreshLockDashboard(
    viewModel: RefreshLockViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.console_copied)

    LaunchedEffect(state.pendingFeedback) {
        val message = state.pendingFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeFeedback()
    }

    Scaffold(
        containerColor = AmoledBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = GlassCardElevated,
                    contentColor = TextPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TopHeaderBar(rootStatus = state.rootStatus)

                AnimatedVisibility(visible = state.rootStatus == RootStatus.DENIED) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StatusWarningMuted,
                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.no_root_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusWarning
                            )
                        }
                    }
                }

                HeroFrequencyCard(
                    activeStatus = state.activeStatus,
                    rootStatus = state.rootStatus,
                    isPolling = state.isPolling,
                    isExecuting = state.isExecuting,
                    onPollStatus = viewModel::pollStatus
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = stringResource(R.string.section_target_rate))
                    RefreshRateGrid(
                        selectedMode = state.selectedMode,
                        activeMode = state.activeStatus?.activeMode,
                        enabled = !state.isExecuting,
                        onSelectMode = viewModel::selectMode
                    )
                    AutoVariableButton(
                        isSelected = state.selectedMode == DisplayMode.AUTO,
                        enabled = !state.isExecuting,
                        onClick = { viewModel.selectMode(DisplayMode.AUTO) }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(text = stringResource(R.string.section_engine_controls))
                    EngineControlsCard(
                        hardLockEnabled = state.hardLockEnabled,
                        ksuModuleEnabled = state.ksuModuleEnabled,
                        isBusy = state.isExecuting,
                        onToggleHardLock = viewModel::toggleHardLock,
                        onToggleKsuModule = viewModel::toggleKsuModule
                    )
                }

                LogConsoleCard(
                    lastResult = state.lastResult,
                    expanded = state.consoleExpanded,
                    onToggleExpanded = viewModel::toggleConsoleExpanded,
                    onCopyLog = { logText ->
                        copyToClipboard(context, logText)
                        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                    },
                    onClearLog = viewModel::clearConsole
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = ClipData.newPlainText("Smart HZ Shell Log", text)
    clipboard?.setPrimaryClip(clip)
}
