package com.example.ui.viewmodel

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.engine.GifEncoder
import com.example.engine.Mp4Encoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CheckState { PENDING, RUNNING, PASSED, FAILED }

data class SetupStep(
    val id: String,
    val label: String,
    val detail: String = "",
    val state: CheckState = CheckState.PENDING
)

data class SetupUiState(
    val steps: List<SetupStep> = listOf(
        SetupStep("android", "Checking Android version"),
        SetupStep("storage", "Preparing project storage"),
        SetupStep("database", "Initializing local Room database"),
        SetupStep("keystore", "Verifying Android Keystore vault"),
        SetupStep("mp4", "Probing H.264 MP4 MediaCodec encoder"),
        SetupStep("gif", "Verifying Animated GIF89a encoder")
    ),
    val progress: Float = 0f,
    val isRunning: Boolean = false,
    val isComplete: Boolean = false,
    val hasFailure: Boolean = false,
    val errorSummary: String? = null
)

class SetupViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    fun runEnvironmentChecks() {
        if (_uiState.value.isRunning) return
        viewModelScope.launch {
            val baseSteps = SetupUiState().steps
            _uiState.value = SetupUiState(steps = baseSteps, isRunning = true, progress = 0f)

            val checks: List<Pair<String, suspend () -> Pair<Boolean, String>>> = listOf(
                "android" to {
                    val sdk = Build.VERSION.SDK_INT
                    val ok = sdk >= 24
                    ok to "Android ${Build.VERSION.RELEASE} (API $sdk)"
                },
                "storage" to {
                    val ok = container.fileStore.probeWriteCapability()
                    ok to if (ok) "App-private storage writable" else "Storage write probe failed"
                },
                "database" to {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            container.aiRepository.ensureDefaultProvidersSeeded()
                            container.projectRepository.getProjectCount()
                        }
                    }
                    result.fold(
                        onSuccess = { count -> true to "Ready ($count local projects)" },
                        onFailure = { e -> false to (e.localizedMessage ?: "Database init error") }
                    )
                },
                "keystore" to {
                    val ok = withContext(Dispatchers.IO) { container.apiKeyVault.verifyKeystoreOperational() }
                    ok to if (ok) "AES-256-GCM vault verified" else "Keystore unavailable on this device"
                },
                "mp4" to {
                    val ok = withContext(Dispatchers.IO) { Mp4Encoder.isH264EncoderAvailable() }
                    ok to if (ok) "Hardware/SW H.264 encoder detected" else "No H.264 encoder found (GIF still works)"
                },
                "gif" to {
                    val ok = withContext(Dispatchers.IO) { GifEncoder.selfTest() }
                    ok to if (ok) "LZW GIF89a self-test passed" else "GIF encoder self-test failed"
                }
            )

            var anyFailure = false
            var firstErr: String? = null
            val mutableSteps = baseSteps.toMutableList()

            checks.forEachIndexed { idx, (id, checkFn) ->
                mutableSteps[idx] = mutableSteps[idx].copy(state = CheckState.RUNNING, detail = "Running...")
                _uiState.value = _uiState.value.copy(
                    steps = mutableSteps.toList(),
                    progress = idx.toFloat() / checks.size.toFloat()
                )
                delay(180)
                val (ok, detail) = runCatching { checkFn() }
                    .getOrElse { false to (it.localizedMessage ?: "Unexpected check failure") }
                mutableSteps[idx] = mutableSteps[idx].copy(
                    state = if (ok) CheckState.PASSED else CheckState.FAILED,
                    detail = detail
                )
                if (!ok) {
                    anyFailure = true
                    if (firstErr == null) firstErr = "${mutableSteps[idx].label}: $detail"
                }
                _uiState.value = _uiState.value.copy(
                    steps = mutableSteps.toList(),
                    progress = (idx + 1).toFloat() / checks.size.toFloat()
                )
            }

            if (!anyFailure) {
                container.preferencesStore.setSetupCompleted(true)
            }
            _uiState.value = _uiState.value.copy(
                steps = mutableSteps.toList(),
                progress = 1f,
                isRunning = false,
                isComplete = !anyFailure,
                hasFailure = anyFailure,
                errorSummary = firstErr
            )
        }
    }

    fun markSetupCompleteAndContinue(onDone: () -> Unit) {
        viewModelScope.launch {
            container.preferencesStore.setSetupCompleted(true)
            onDone()
        }
    }
}
