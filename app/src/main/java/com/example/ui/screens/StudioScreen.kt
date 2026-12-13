package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.PromptCatalog
import com.example.data.StarterPrompt
import com.example.data.StylePreset
import com.example.ui.ActiveWebsite
import com.example.ui.InspectorTab
import com.example.ui.StudioUiState
import com.example.ui.ViewportMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.io.File

@Composable
fun StudioScreen(
    studioState: StudioUiState,
    onPromptChange: (String) -> Unit,
    onSelectPreset: (StylePreset) -> Unit,
    onApplyStarter: (StarterPrompt) -> Unit,
    onGenerateClick: () -> Unit,
    onRefineInputChange: (String) -> Unit,
    onRefineClick: () -> Unit,
    onSetInspectorTab: (InspectorTab) -> Unit,
    onToggleViewport: () -> Unit,
    onSaveClick: () -> Unit,
    onCloseActiveSite: () -> Unit,
    onClearError: () -> Unit,
    onShowStatus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = studioState.activeSite != null && !studioState.isGenerating) {
        onCloseActiveSite()
    }

    val activeSite = studioState.activeSite
    if (activeSite == null) {
        PromptComposerView(
            studioState = studioState,
            onPromptChange = onPromptChange,
            onSelectPreset = onSelectPreset,
            onApplyStarter = onApplyStarter,
            onGenerateClick = onGenerateClick,
            onClearError = onClearError,
            modifier = modifier
        )
    } else {
        WebsiteWorkspaceView(
            activeSite = activeSite,
            studioState = studioState,
            onRefineInputChange = onRefineInputChange,
            onRefineClick = onRefineClick,
            onSetInspectorTab = onSetInspectorTab,
            onToggleViewport = onToggleViewport,
            onSaveClick = onSaveClick,
            onCloseActiveSite = onCloseActiveSite,
            onClearError = onClearError,
            onShowStatus = onShowStatus,
            modifier = modifier
        )
    }
}

@Composable
private fun PromptComposerView(
    studioState: StudioUiState,
    onPromptChange: (String) -> Unit,
    onSelectPreset: (StylePreset) -> Unit,
    onApplyStarter: (StarterPrompt) -> Unit,
    onGenerateClick: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Compact Studio Hero Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero),
                        contentDescription = "AI website builder studio banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Prompt to Live Website",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Describe your site, pick a visual aesthetic, and preview real HTML/CSS/JS instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.85f)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = studioState.errorMessage != null) {
                ErrorBanner(
                    message = studioState.errorMessage.orEmpty(),
                    onDismiss = onClearError
                )
            }

            if (studioState.isGenerating) {
                StreamingForgeCard(
                    charsCount = studioState.streamedChars,
                    isRefining = false
                )
            }

            // Prompt Input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.prompt_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (studioState.promptInput.isNotEmpty() && !studioState.isGenerating) {
                        TextButton(
                            onClick = { onPromptChange("") },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }

                OutlinedTextField(
                    value = studioState.promptInput,
                    onValueChange = onPromptChange,
                    placeholder = { Text(stringResource(R.string.prompt_placeholder)) },
                    enabled = !studioState.isGenerating,
                    minLines = 4,
                    maxLines = 7,
                    shape = MaterialTheme.shapes.medium,
                    supportingText = {
                        Text("${studioState.promptInput.length}/2000")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_input")
                )
            }

            // Style Preset Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Visual Direction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(StylePreset.entries) { preset ->
                        FilterChip(
                            selected = studioState.selectedPreset == preset,
                            onClick = { if (!studioState.isGenerating) onSelectPreset(preset) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            // Primary Forge Action
            Button(
                onClick = onGenerateClick,
                enabled = !studioState.isGenerating && studioState.promptInput.isNotBlank(),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("forge_website_button")
            ) {
                if (studioState.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.generating_status))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.generate_website),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            // One-tap Starter Templates
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Instant Templates",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(PromptCatalog.starters) { starter ->
                        Card(
                            onClick = { if (!studioState.isGenerating) onApplyStarter(starter) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .width(220.dp)
                                .testTag("starter_card_${starter.title.lowercase().replace(" ", "_")}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = starter.preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = starter.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = starter.prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebsiteWorkspaceView(
    activeSite: ActiveWebsite,
    studioState: StudioUiState,
    onRefineInputChange: (String) -> Unit,
    onRefineClick: () -> Unit,
    onSetInspectorTab: (InspectorTab) -> Unit,
    onToggleViewport: () -> Unit,
    onSaveClick: () -> Unit,
    onCloseActiveSite: () -> Unit,
    onClearError: () -> Unit,
    onShowStatus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Workspace Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onCloseActiveSite,
                enabled = !studioState.isGenerating,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("workspace_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to prompt composer"
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSite.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${activeSite.stylePreset.label} • v${activeSite.revisionCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = { shareHtmlFile(context, activeSite.title, activeSite.htmlContent, onShowStatus) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("share_html_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.share_html),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }

            OutlinedButton(
                onClick = onSaveClick,
                enabled = !studioState.isSaving && !studioState.isGenerating,
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("save_site_button")
            ) {
                if (studioState.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    val savedAndSynced = activeSite.savedId != null && !activeSite.hasUnsavedChanges
                    Icon(
                        imageVector = if (savedAndSynced) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            savedAndSynced -> "Saved"
                            activeSite.savedId != null -> "Update"
                            else -> "Save"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Inspector Mode + Viewport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = studioState.inspectorTab == InspectorTab.PREVIEW,
                    onClick = { onSetInspectorTab(InspectorTab.PREVIEW) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("tab_preview")
                ) {
                    Text(stringResource(R.string.preview_tab))
                }
                SegmentedButton(
                    selected = studioState.inspectorTab == InspectorTab.CODE,
                    onClick = { onSetInspectorTab(InspectorTab.CODE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("tab_code")
                ) {
                    Text(stringResource(R.string.code_tab))
                }
            }

            if (studioState.inspectorTab == InspectorTab.PREVIEW) {
                IconButton(
                    onClick = onToggleViewport,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("viewport_toggle_button")
                ) {
                    Icon(
                        imageVector = if (studioState.viewportMode == ViewportMode.MOBILE) {
                            Icons.Rounded.Smartphone
                        } else {
                            Icons.Rounded.DesktopWindows
                        },
                        contentDescription = if (studioState.viewportMode == ViewportMode.MOBILE) {
                            "Switch to wide preview"
                        } else {
                            "Switch to mobile preview"
                        },
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(activeSite.htmlContent))
                        onShowStatus("HTML copied to clipboard.")
                    },
                    modifier = Modifier.testTag("copy_html_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.copy_html))
                }
            }
        }

        AnimatedVisibility(visible = studioState.errorMessage != null) {
            ErrorBanner(
                message = studioState.errorMessage.orEmpty(),
                onDismiss = onClearError
            )
        }

        // Main Preview / Code Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (studioState.inspectorTab == InspectorTab.PREVIEW) {
                val frameModifier = if (studioState.viewportMode == ViewportMode.MOBILE) {
                    Modifier
                        .widthIn(max = 390.dp)
                        .fillMaxHeight()
                } else {
                    Modifier.fillMaxSize()
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    tonalElevation = 2.dp,
                    modifier = frameModifier
                ) {
                    WebsiteWebView(
                        htmlContent = activeSite.htmlContent,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                CodeInspectorPanel(
                    htmlContent = activeSite.htmlContent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (studioState.isGenerating && studioState.isRefining) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Refining website… ${studioState.streamedChars} chars",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Bottom AI Refinement Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = studioState.refineInput,
                onValueChange = onRefineInputChange,
                placeholder = { Text(stringResource(R.string.refine_placeholder)) },
                enabled = !studioState.isGenerating,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(1f)
                    .testTag("refine_input")
            )
            Button(
                onClick = onRefineClick,
                enabled = !studioState.isGenerating && studioState.refineInput.isNotBlank(),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("refine_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.refine_button),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebsiteWebView(
    htmlContent: String,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
            }
        },
        update = { webView ->
            val previousHtml = webView.tag as? String
            if (previousHtml != htmlContent) {
                webView.tag = htmlContent
                webView.loadDataWithBaseURL(
                    "https://siteforge.local/",
                    htmlContent,
                    "text/html",
                    "utf-8",
                    null
                )
            }
        },
        modifier = modifier.testTag("website_webview")
    )
}

@Composable
private fun CodeInspectorPanel(
    htmlContent: String,
    modifier: Modifier = Modifier
) {
    val lineCount = htmlContent.count { it == '\n' } + 1
    val kbSize = (htmlContent.toByteArray().size / 1024.0)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "index.html",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "$lineCount lines • ${"%.1f".format(kbSize)} KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = htmlContent,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StreamingForgeCard(
    charsCount: Int,
    isRefining: Boolean
) {
    val transition = rememberInfiniteTransition(label = "forge_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .size(20.dp)
                        .alpha(alpha)
                )
                Text(
                    text = if (isRefining) "Applying AI refinements…" else stringResource(R.string.generating_status),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                if (charsCount > 0) {
                    Text(
                        text = "$charsCount chars",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun shareHtmlFile(
    context: Context,
    title: String,
    htmlContent: String,
    onStatus: (String) -> Unit
) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "website" }
        val outFile = File(exportDir, "$safeName.html")
        outFile.writeText(htmlContent)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_SUBJECT, "$title — SiteForge HTML")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export $safeName.html"))
    } catch (e: Exception) {
        onStatus("Could not share HTML file: ${e.localizedMessage ?: "error"}")
    }
}
