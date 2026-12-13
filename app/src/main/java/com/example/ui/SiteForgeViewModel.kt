package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.WebsiteGeneratorService
import com.example.data.StarterPrompt
import com.example.data.StylePreset
import com.example.data.WebsiteProject
import com.example.data.WebsiteRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "SiteForgeVM"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data class Success(val sites: List<WebsiteProject>) : LibraryUiState
    data class Error(val message: String) : LibraryUiState
}

enum class InspectorTab { PREVIEW, CODE }
enum class ViewportMode { MOBILE, WIDE }

data class ActiveWebsite(
    val savedId: String? = null,
    val title: String,
    val prompt: String,
    val stylePreset: StylePreset,
    val summary: String,
    val htmlContent: String,
    val revisionCount: Long = 1L,
    val hasUnsavedChanges: Boolean = true
)

data class StudioUiState(
    val promptInput: String = "",
    val selectedPreset: StylePreset = StylePreset.DARK_CYBER,
    val activeSite: ActiveWebsite? = null,
    val isGenerating: Boolean = false,
    val isRefining: Boolean = false,
    val streamedChars: Int = 0,
    val refineInput: String = "",
    val inspectorTab: InspectorTab = InspectorTab.PREVIEW,
    val viewportMode: ViewportMode = ViewportMode.MOBILE,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class SiteForgeViewModel(
    private val repository: WebsiteRepository,
    private val generatorService: WebsiteGeneratorService,
    private val currentUserId: String
) : ViewModel() {

    val libraryState: StateFlow<LibraryUiState> = repository.observeWebsites(currentUserId)
        .map<List<WebsiteProject>, LibraryUiState> { sites -> LibraryUiState.Success(sites) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved websites", rootError)
            emit(LibraryUiState.Error(rootError.message ?: "Failed to load saved sites"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = LibraryUiState.Loading
        )

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    fun updatePrompt(value: String) {
        _studioState.update { it.copy(promptInput = value.take(2000), errorMessage = null) }
    }

    fun selectPreset(preset: StylePreset) {
        _studioState.update { it.copy(selectedPreset = preset) }
    }

    fun applyStarterPrompt(starter: StarterPrompt, autoGenerate: Boolean = false) {
        _studioState.update {
            it.copy(
                promptInput = starter.prompt,
                selectedPreset = starter.preset,
                errorMessage = null
            )
        }
        if (autoGenerate) {
            generateWebsite()
        }
    }

    fun updateRefineInput(value: String) {
        _studioState.update { it.copy(refineInput = value.take(1000), errorMessage = null) }
    }

    fun setInspectorTab(tab: InspectorTab) {
        _studioState.update { it.copy(inspectorTab = tab) }
    }

    fun toggleViewportMode() {
        _studioState.update { state ->
            val next = if (state.viewportMode == ViewportMode.MOBILE) ViewportMode.WIDE else ViewportMode.MOBILE
            state.copy(viewportMode = next)
        }
    }

    fun generateWebsite() {
        val currentPrompt = _studioState.value.promptInput.trim()
        if (currentPrompt.isEmpty()) {
            _studioState.update { it.copy(errorMessage = "Describe the website you want to create first.") }
            return
        }
        if (_studioState.value.isGenerating) return

        val preset = _studioState.value.selectedPreset
        viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isGenerating = true,
                    isRefining = false,
                    streamedChars = 0,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val generated = generatorService.generateWebsite(
                    prompt = currentPrompt,
                    stylePreset = preset,
                    onProgressChars = { count ->
                        _studioState.update { it.copy(streamedChars = count) }
                    }
                )
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        isRefining = false,
                        activeSite = ActiveWebsite(
                            savedId = null,
                            title = generated.title,
                            prompt = currentPrompt,
                            stylePreset = preset,
                            summary = generated.summary,
                            htmlContent = generated.htmlContent,
                            revisionCount = 1L,
                            hasUnsavedChanges = true
                        ),
                        inspectorTab = InspectorTab.PREVIEW,
                        refineInput = "",
                        statusMessage = "Website forged! Previewing live."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Website generation timed out after fallback", e)
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Generation timed out. Try a shorter prompt or retry."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Website generation failed", e)
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate website."
                    )
                }
            }
        }
    }

    fun refineCurrentSite() {
        val active = _studioState.value.activeSite ?: return
        val instruction = _studioState.value.refineInput.trim()
        if (instruction.isEmpty()) {
            _studioState.update { it.copy(errorMessage = "Enter what you'd like to change or add.") }
            return
        }
        if (_studioState.value.isGenerating) return

        viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isGenerating = true,
                    isRefining = true,
                    streamedChars = 0,
                    errorMessage = null
                )
            }
            try {
                val updated = generatorService.refineWebsite(
                    currentTitle = active.title,
                    currentHtml = active.htmlContent,
                    stylePreset = active.stylePreset,
                    refinementInstruction = instruction,
                    onProgressChars = { count ->
                        _studioState.update { it.copy(streamedChars = count) }
                    }
                )
                val nextRev = (active.revisionCount + 1L).coerceAtMost(1000L)
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        isRefining = false,
                        refineInput = "",
                        activeSite = active.copy(
                            title = updated.title,
                            prompt = instruction,
                            summary = updated.summary,
                            htmlContent = updated.htmlContent,
                            revisionCount = nextRev,
                            hasUnsavedChanges = true
                        ),
                        statusMessage = "Applied changes (v$nextRev)."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Refinement timed out", e)
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        isRefining = false,
                        errorMessage = "Refinement timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Website refinement failed", e)
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        isRefining = false,
                        errorMessage = e.localizedMessage ?: "Failed to refine website."
                    )
                }
            }
        }
    }

    fun saveCurrentSite() {
        val active = _studioState.value.activeSite ?: return
        if (_studioState.value.isSaving) return

        viewModelScope.launch {
            _studioState.update { it.copy(isSaving = true, errorMessage = null) }
            val existingId = active.savedId
            if (existingId == null) {
                val result = repository.saveNewWebsite(
                    userId = currentUserId,
                    title = active.title,
                    prompt = active.prompt,
                    stylePreset = active.stylePreset.label,
                    summary = active.summary,
                    htmlContent = active.htmlContent
                )
                result.onSuccess { newId ->
                    _studioState.update {
                        it.copy(
                            isSaving = false,
                            activeSite = active.copy(savedId = newId, hasUnsavedChanges = false),
                            statusMessage = "Saved to your cloud library."
                        )
                    }
                }.onFailure { err ->
                    _studioState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to save website."
                        )
                    }
                }
            } else {
                val result = repository.updateWebsite(
                    userId = currentUserId,
                    siteId = existingId,
                    title = active.title,
                    prompt = active.prompt,
                    stylePreset = active.stylePreset.label,
                    summary = active.summary,
                    htmlContent = active.htmlContent,
                    revisionCount = active.revisionCount
                )
                result.onSuccess {
                    _studioState.update {
                        it.copy(
                            isSaving = false,
                            activeSite = active.copy(hasUnsavedChanges = false),
                            statusMessage = "Saved changes to cloud."
                        )
                    }
                }.onFailure { err ->
                    _studioState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to update website."
                        )
                    }
                }
            }
        }
    }

    fun openSavedSite(project: WebsiteProject) {
        val matchedPreset = StylePreset.entries.firstOrNull {
            it.label.equals(project.stylePreset, ignoreCase = true) ||
                it.name.equals(project.stylePreset, ignoreCase = true)
        } ?: StylePreset.DARK_CYBER

        _studioState.update {
            it.copy(
                promptInput = project.prompt,
                selectedPreset = matchedPreset,
                activeSite = ActiveWebsite(
                    savedId = project.id,
                    title = project.title,
                    prompt = project.prompt,
                    stylePreset = matchedPreset,
                    summary = project.summary,
                    htmlContent = project.htmlContent,
                    revisionCount = project.revisionCount.coerceAtLeast(1L),
                    hasUnsavedChanges = false
                ),
                inspectorTab = InspectorTab.PREVIEW,
                refineInput = "",
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun deleteSavedSite(siteId: String) {
        viewModelScope.launch {
            val result = repository.deleteWebsite(currentUserId, siteId)
            result.onSuccess {
                _studioState.update { state ->
                    val clearedActive = if (state.activeSite?.savedId == siteId) {
                        state.activeSite.copy(savedId = null, hasUnsavedChanges = true)
                    } else {
                        state.activeSite
                    }
                    state.copy(
                        activeSite = clearedActive,
                        statusMessage = "Site deleted."
                    )
                }
            }.onFailure { err ->
                _studioState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Failed to delete site.")
                }
            }
        }
    }

    fun closeActiveSite() {
        _studioState.update {
            it.copy(
                activeSite = null,
                refineInput = "",
                errorMessage = null
            )
        }
    }

    fun showStatus(message: String) {
        _studioState.update { it.copy(statusMessage = message) }
    }

    fun clearStatus() {
        _studioState.update { it.copy(statusMessage = null) }
    }

    fun clearError() {
        _studioState.update { it.copy(errorMessage = null) }
    }
}
