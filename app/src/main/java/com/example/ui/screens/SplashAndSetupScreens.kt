package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FlipaclipLogo
import com.example.ui.components.FlipaclipWordmark
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.StudioCard
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlipaclipBrushes
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CheckState
import com.example.ui.viewmodel.SetupStep
import com.example.ui.viewmodel.SetupViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    setupCompleted: Boolean,
    onFinished: (goToSetup: Boolean) -> Unit
) {
    val transition = rememberInfiniteTransition(label = "splashArc")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "pulse"
    )

    LaunchedEffect(setupCompleted) {
        delay(1250)
        onFinished(!setupCompleted)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Subtle ambient cyan/purple radial lighting
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricCyan.copy(alpha = glowPulse * 0.45f), Color.Transparent),
                    center = center.copy(y = center.y - 80f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = center.copy(y = center.y - 80f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonPurple.copy(alpha = glowPulse * 0.35f), Color.Transparent),
                    center = center.copy(x = center.x + 120f, y = center.y + 40f),
                    radius = size.minDimension * 0.5f
                ),
                radius = size.minDimension * 0.5f,
                center = center.copy(x = center.x + 120f, y = center.y + 40f)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            FlipaclipLogo(size = 132.dp, cornerRadius = 32.dp, glow = true)
            Spacer(Modifier.height(28.dp))
            FlipaclipWordmark(fontSizeSp = 32)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Animate • Create • Explore with AI",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(42.dp))
            // Glowing rotating cyan/purple loading ring
            Canvas(modifier = Modifier.size(46.dp)) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, ElectricCyan, ElectricBlue, NeonPurple)),
                    startAngle = angle,
                    sweepAngle = 290f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onContinue: () -> Unit,
    onOpenAiSetup: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.runEnvironmentChecks()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Welcome to\nFlipaclip AI",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Verifying your local animation studio environment...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            FlipaclipLogo(size = 112.dp, cornerRadius = 28.dp, glow = true)
            Spacer(Modifier.height(28.dp))

            Text(
                text = "${(state.progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleLarge,
                color = ElectricCyan
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { state.progress },
                color = ElectricCyan,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
            )
            Spacer(Modifier.height(24.dp))

            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    state.steps.forEach { step ->
                        SetupStepRow(step)
                    }
                }
            }

            if (state.hasFailure && state.errorSummary != null) {
                Spacer(Modifier.height(16.dp))
                StudioCard(
                    backgroundColor = StatusError.copy(alpha = 0.12f),
                    borderColor = StatusError.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "One or more checks reported an issue",
                            style = MaterialTheme.typography.titleSmall,
                            color = StatusError
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.errorSummary.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            if (state.isComplete) {
                GradientPrimaryButton(
                    text = "Start Creating",
                    onClick = onContinue,
                    brush = FlipaclipBrushes.MyAiCtaGradient,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "setup_continue_button"
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenAiSetup,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setup_configure_ai_button")
                ) {
                    Text("Configure My AI Providers (Optional)")
                }
            } else if (state.hasFailure) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { viewModel.runEnvironmentChecks() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("setup_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Checks")
                    }
                    GradientPrimaryButton(
                        text = "Continue Anyway",
                        onClick = { viewModel.markSetupCompleteAndContinue(onContinue) },
                        modifier = Modifier.weight(1f),
                        testTag = "setup_skip_button"
                    )
                }
            } else {
                Text(
                    text = "Running real on-device hardware & storage checks...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SetupStepRow(step: SetupStep) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        when (step.state) {
            CheckState.PENDING -> Icon(
                imageVector = Icons.Filled.RadioButtonUnchecked,
                contentDescription = "Pending",
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
            CheckState.RUNNING -> CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = ElectricCyan,
                modifier = Modifier.size(20.dp)
            )
            CheckState.PASSED -> Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Passed",
                tint = StatusSuccess,
                modifier = Modifier.size(20.dp)
            )
            CheckState.FAILED -> Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Failed",
                tint = StatusError,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (step.detail.isNotBlank()) {
                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (step.state) {
                        CheckState.PASSED -> StatusSuccess.copy(alpha = 0.9f)
                        CheckState.FAILED -> StatusError
                        else -> TextSecondary
                    }
                )
            }
        }
    }
}
