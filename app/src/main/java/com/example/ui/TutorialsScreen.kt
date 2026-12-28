package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AiToolTutorial
import com.example.model.AiTutorialsCatalog
import com.example.model.ImageEditPrompt
import com.example.model.PromptCategory
import com.example.model.VideoEditPrompt
import com.example.model.VideoPromptCategory
import com.example.processing.CertificateData
import com.example.ui.theme.StudioColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class TutorialsTabMode(
    val label: String,
    val icon: ImageVector
) {
    TOOLS("Photo AI", Icons.Rounded.School),
    PROMPTS("Prompts", Icons.Rounded.AutoAwesome),
    VIDEO("Video AI", Icons.Rounded.Videocam)
}

private data class ToolVisualStyle(
    val accent: Color,
    val icon: ImageVector,
    val shortName: String
)

@Composable
private fun toolVisualStyle(toolId: String): ToolVisualStyle = when (toolId) {
    "gemini" -> ToolVisualStyle(StudioColors.ToolGemini, Icons.Rounded.AutoAwesome, "Gemini")
    "chatgpt" -> ToolVisualStyle(StudioColors.ToolChatGpt, Icons.Rounded.ChatBubbleOutline, "ChatGPT")
    "midjourney" -> ToolVisualStyle(StudioColors.ToolMidjourney, Icons.Rounded.Palette, "Midjourney")
    "firefly" -> ToolVisualStyle(StudioColors.ToolFirefly, Icons.Rounded.AutoFixHigh, "Firefly")
    "veo" -> ToolVisualStyle(StudioColors.ToolGemini, Icons.Rounded.Videocam, "Veo")
    "sora" -> ToolVisualStyle(StudioColors.ToolChatGpt, Icons.Rounded.AutoAwesome, "Sora")
    "runway" -> ToolVisualStyle(StudioColors.ToolMidjourney, Icons.Rounded.PlayArrow, "Runway")
    "capcut" -> ToolVisualStyle(StudioColors.ToolFirefly, Icons.Rounded.Brush, "CapCut")
    else -> ToolVisualStyle(StudioColors.ToolIdeogram, Icons.Rounded.TextFields, "Ideogram")
}

@Composable
private fun categoryAccent(category: PromptCategory): Color = when (category) {
    PromptCategory.ALL -> StudioColors.Accent
    PromptCategory.PORTRAITS -> StudioColors.ToolGemini
    PromptCategory.BACKGROUNDS -> StudioColors.ToolChatGpt
    PromptCategory.BUSINESS -> StudioColors.ToolMidjourney
    PromptCategory.RESTORE -> StudioColors.ToolFirefly
    PromptCategory.CREATIVE -> StudioColors.ToolIdeogram
}

private fun categoryIcon(category: PromptCategory): ImageVector = when (category) {
    PromptCategory.ALL -> Icons.Rounded.AutoAwesome
    PromptCategory.PORTRAITS -> Icons.Rounded.Face
    PromptCategory.BACKGROUNDS -> Icons.Rounded.Landscape
    PromptCategory.BUSINESS -> Icons.Rounded.ShoppingBag
    PromptCategory.RESTORE -> Icons.Rounded.Healing
    PromptCategory.CREATIVE -> Icons.Rounded.Brush
}

@Composable
fun TutorialsScreen(
    isSignedIn: Boolean,
    completedToolIds: Set<String>,
    certificateData: CertificateData?,
    isExportingCertificate: Boolean,
    onToggleToolCompleted: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onDownloadCertificatePdf: () -> Unit,
    onSaveCertificatePng: () -> Unit,
    onShareCertificatePdf: () -> Unit,
    onCopyPromptSuccess: (String) -> Unit,
    onSharePrompt: (String, String) -> Unit,
    requestedToolId: String? = null,
    onRequestedToolHandled: () -> Unit = {}
) {
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableStateOf(TutorialsTabMode.TOOLS) }
    var selectedCategory by rememberSaveable { mutableStateOf(PromptCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSavedOnly by rememberSaveable { mutableStateOf(false) }
    var savedPromptIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var expandedToolId by rememberSaveable { mutableStateOf(AiTutorialsCatalog.toolTutorials.first().id) }
    var expandedPromptId by rememberSaveable { mutableStateOf(AiTutorialsCatalog.editingPrompts.first().id) }
    var selectedVideoCategory by rememberSaveable { mutableStateOf(VideoPromptCategory.ALL) }
    var expandedVideoToolId by rememberSaveable { mutableStateOf(AiTutorialsCatalog.videoToolTutorials.first().id) }
    var expandedVideoPromptId by rememberSaveable { mutableStateOf(AiTutorialsCatalog.videoPrompts.first().id) }
    var recentCopiedKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requestedToolId) {
        if (!requestedToolId.isNullOrBlank()) {
            val targetIdx = AiTutorialsCatalog.toolTutorials.indexOfFirst { it.id == requestedToolId }
            if (targetIdx >= 0) {
                mode = TutorialsTabMode.TOOLS
                expandedToolId = requestedToolId
                listState.animateScrollToItem(6 + targetIdx)
            }
            onRequestedToolHandled()
        }
    }

    LaunchedEffect(recentCopiedKey) {
        if (recentCopiedKey != null) {
            delay(2000L)
            recentCopiedKey = null
        }
    }

    val filteredPrompts = remember(selectedCategory, searchQuery, showSavedOnly, savedPromptIds) {
        val q = searchQuery.trim().lowercase()
        AiTutorialsCatalog.editingPrompts.filter { prompt ->
            val categoryMatch = selectedCategory == PromptCategory.ALL || prompt.category == selectedCategory
            val savedMatch = !showSavedOnly || savedPromptIds.contains(prompt.id)
            val queryMatch = q.isEmpty() ||
                prompt.title.lowercase().contains(q) ||
                prompt.eli5Summary.lowercase().contains(q) ||
                prompt.promptText.lowercase().contains(q) ||
                prompt.recommendedTool.lowercase().contains(q)
            categoryMatch && savedMatch && queryMatch
        }
    }

    var basicsExpanded by rememberSaveable { mutableStateOf(true) }

    val jumpToTool: (String, Int) -> Unit = { toolId, index ->
        mode = TutorialsTabMode.TOOLS
        expandedToolId = toolId
        scope.launch {
            // Items before tool list: header (0), basics (1), workflow (2), cert card (3), mode toggle (4), quick jump (5)
            listState.animateScrollToItem(6 + index)
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 16.dp

        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 14.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "tutorials_header") {
                TutorialsHeroBanner()
            }

            item(key = "zero_tech_basics") {
                ZeroTechBasicsCard(
                    expanded = basicsExpanded,
                    onToggleExpand = { basicsExpanded = !basicsExpanded }
                )
            }

            item(key = "tutorials_workflow_strip") {
                HowItWorksStrip()
            }

            item(key = "course_progress_certificate") {
                CourseProgressAndCertificateCard(
                    tools = AiTutorialsCatalog.toolTutorials,
                    completedToolIds = completedToolIds,
                    isSignedIn = isSignedIn,
                    certificateData = certificateData,
                    isExportingCertificate = isExportingCertificate,
                    onJumpToTool = jumpToTool,
                    onRequestSignIn = onRequestSignIn,
                    onDownloadPdf = onDownloadCertificatePdf,
                    onSaveImage = onSaveCertificatePng,
                    onSharePdf = onShareCertificatePdf
                )
            }

            item(key = "tutorials_mode_toggle") {
                TutorialsModeSwitcher(
                    activeMode = mode,
                    onSelectMode = { mode = it }
                )
            }

            if (mode == TutorialsTabMode.TOOLS) {
                item(key = "tools_quick_jump") {
                    ToolQuickJumpRail(
                        tools = AiTutorialsCatalog.toolTutorials,
                        activeToolId = expandedToolId,
                        completedToolIds = completedToolIds,
                        onSelectTool = jumpToTool
                    )
                }

                itemsIndexed(
                    items = AiTutorialsCatalog.toolTutorials,
                    key = { _, tool -> tool.id }
                ) { index, tool ->
                    val copyKey = "tool_${tool.id}"
                    val isCompleted = completedToolIds.contains(tool.id)
                    val nextTool = AiTutorialsCatalog.toolTutorials.getOrNull(index + 1)

                    AiToolTutorialCard(
                        tool = tool,
                        stepNumber = index + 1,
                        expanded = expandedToolId == tool.id,
                        isCompleted = isCompleted,
                        hasNextTool = nextTool != null,
                        isRecentlyCopied = recentCopiedKey == copyKey,
                        onToggleExpand = {
                            expandedToolId = if (expandedToolId == tool.id) "" else tool.id
                        },
                        onToggleComplete = {
                            if (!isCompleted && nextTool != null) {
                                onToggleToolCompleted(tool.id)
                                expandedToolId = nextTool.id
                                scope.launch {
                                    listState.animateScrollToItem(6 + index + 1)
                                }
                            } else {
                                onToggleToolCompleted(tool.id)
                                if (!isCompleted && completedToolIds.size + 1 == AiTutorialsCatalog.toolTutorials.size) {
                                    scope.launch {
                                        listState.animateScrollToItem(3)
                                    }
                                }
                            }
                        },
                        onCopyStarterPrompt = {
                            clipboardManager.setText(AnnotatedString(tool.starterPrompt))
                            recentCopiedKey = copyKey
                            onCopyPromptSuccess("Copied! Open ${tool.toolName}, hold in the typing box, and tap Paste.")
                        },
                        onShareStarterPrompt = {
                            onSharePrompt("${tool.toolName} Practice Sentence", tool.starterPrompt)
                        }
                    )
                }
            } else if (mode == TutorialsTabMode.PROMPTS) {
                item(key = "prompts_filter_controls") {
                    PromptFilterHeader(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        showSavedOnly = showSavedOnly,
                        savedCount = savedPromptIds.size,
                        onToggleSavedOnly = { showSavedOnly = !showSavedOnly },
                        filteredCount = filteredPrompts.size,
                        totalCount = AiTutorialsCatalog.editingPrompts.size
                    )
                }

                if (filteredPrompts.isEmpty()) {
                    item(key = "prompts_empty") {
                        EmptyPromptsCard(
                            searchQuery = searchQuery,
                            showSavedOnly = showSavedOnly,
                            onReset = {
                                searchQuery = ""
                                selectedCategory = PromptCategory.ALL
                                showSavedOnly = false
                            }
                        )
                    }
                } else {
                    items(
                        items = filteredPrompts,
                        key = { it.id }
                    ) { prompt ->
                        val copyKey = "prompt_${prompt.id}"
                        val isSaved = savedPromptIds.contains(prompt.id)
                        val isExpanded = expandedPromptId == prompt.id
                        ImageEditPromptCard(
                            prompt = prompt,
                            isExpanded = isExpanded,
                            isSaved = isSaved,
                            isRecentlyCopied = recentCopiedKey == copyKey,
                            onToggleExpand = {
                                expandedPromptId = if (isExpanded) "" else prompt.id
                            },
                            onToggleSave = {
                                savedPromptIds = if (isSaved) {
                                    savedPromptIds - prompt.id
                                } else {
                                    savedPromptIds + prompt.id
                                }
                            },
                            onCopy = {
                                clipboardManager.setText(AnnotatedString(prompt.promptText))
                                recentCopiedKey = copyKey
                                onCopyPromptSuccess("Copied! Open your AI app, hold in the typing box, and tap Paste.")
                            },
                            onShare = {
                                onSharePrompt("OvaAI Sentence · ${prompt.title}", prompt.promptText)
                            }
                        )
                    }
                }
            } else {
                item(key = "video_ai_intro") {
                    VideoAiIntroCard()
                }

                itemsIndexed(
                    items = AiTutorialsCatalog.videoToolTutorials,
                    key = { _, tool -> "video_tool_${tool.id}" }
                ) { index, tool ->
                    val copyKey = "video_tool_${tool.id}"
                    AiToolTutorialCard(
                        tool = tool,
                        stepNumber = index + 1,
                        expanded = expandedVideoToolId == tool.id,
                        isCompleted = false,
                        hasNextTool = index + 1 < AiTutorialsCatalog.videoToolTutorials.size,
                        isRecentlyCopied = recentCopiedKey == copyKey,
                        onToggleExpand = {
                            expandedVideoToolId = if (expandedVideoToolId == tool.id) "" else tool.id
                        },
                        onToggleComplete = {
                            val nextTool = AiTutorialsCatalog.videoToolTutorials.getOrNull(index + 1)
                            expandedVideoToolId = nextTool?.id ?: ""
                        },
                        onCopyStarterPrompt = {
                            clipboardManager.setText(AnnotatedString(tool.starterPrompt))
                            recentCopiedKey = copyKey
                            onCopyPromptSuccess("Copied! Open ${tool.toolName}, hold in the typing box, and tap Paste.")
                        },
                        onShareStarterPrompt = {
                            onSharePrompt("${tool.toolName} Video Starter Prompt", tool.starterPrompt)
                        }
                    )
                }

                item(key = "video_prompts_header") {
                    VideoPromptCategoryBar(
                        selectedCategory = selectedVideoCategory,
                        onSelectCategory = { selectedVideoCategory = it }
                    )
                }

                val filteredVideoPrompts = AiTutorialsCatalog.videoPrompts.filter { prompt ->
                    selectedVideoCategory == VideoPromptCategory.ALL || prompt.category == selectedVideoCategory
                }
                items(
                    items = filteredVideoPrompts,
                    key = { "video_prompt_${it.id}" }
                ) { prompt ->
                    val copyKey = "video_prompt_${prompt.id}"
                    val isExpanded = expandedVideoPromptId == prompt.id
                    VideoPromptCard(
                        prompt = prompt,
                        isExpanded = isExpanded,
                        isRecentlyCopied = recentCopiedKey == copyKey,
                        onToggleExpand = {
                            expandedVideoPromptId = if (isExpanded) "" else prompt.id
                        },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(prompt.promptText))
                            recentCopiedKey = copyKey
                            onCopyPromptSuccess("Copied! Paste this into your AI video app.")
                        },
                        onShare = {
                            onSharePrompt("OvaAI Video Prompt · ${prompt.title}", prompt.promptText)
                        }
                    )
                }
            }

            item(key = "tutorials_parent_footer") {
                ParentCompanyBadge(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun TutorialsHeroBanner() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.AccentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(198.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_tutorials_hero_1796457713037),
                contentDescription = "OvaAI Photo School illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioColors.Background.copy(alpha = 0.28f),
                                StudioColors.Background.copy(alpha = 0.72f),
                                StudioColors.Background.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioColors.Background.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, StudioColors.AccentBorder),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "NO TECH SKILLS NEEDED · FREE TO LEARN",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.AccentBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    ThemeToggleButton()
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Easy AI Photo Guide",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            lineHeight = 29.sp
                        ),
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = "Step-by-step phone lessons for complete beginners — zero computer skills or sign-up required. Sign in later only to download your certificate.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = StudioColors.TextSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun ZeroTechBasicsCard(
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.AccentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp)
                    .testTag("zero_tech_basics_header"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(StudioColors.AccentTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HelpOutline,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "START HERE · 1-MINUTE PHONE BASICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.Accent
                    )
                    Text(
                        text = "Never used AI or Copy & Paste before?",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                }
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Hide basics guide" else "Show basics guide",
                        tint = StudioColors.Accent
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiTutorialsCatalog.zeroTechBasics.forEach { basic ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioColors.SurfaceInset)
                                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = basic.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = StudioColors.AccentBright
                            )
                            Text(
                                text = basic.explanation,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                ),
                                color = StudioColors.TextSoft
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HowItWorksStrip() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniWorkflowChip(
                icon = Icons.Rounded.AutoFixHigh,
                title = "1. Read 5 guides",
                subtitle = "Plain English",
                accent = StudioColors.ToolGemini,
                modifier = Modifier.weight(1f)
            )
            MiniWorkflowChip(
                icon = Icons.Rounded.ContentCopy,
                title = "2. Copy & paste",
                subtitle = "24 sentences",
                accent = StudioColors.ToolMidjourney,
                modifier = Modifier.weight(1f)
            )
            MiniWorkflowChip(
                icon = Icons.Rounded.Collections,
                title = "3. Earn cert",
                subtitle = "Save on sign-in",
                accent = StudioColors.ToolChatGpt,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MiniWorkflowChip(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.SurfaceInset)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
            color = StudioColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            color = StudioColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TutorialsModeSwitcher(
    activeMode: TutorialsTabMode,
    onSelectMode: (TutorialsTabMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TutorialsTabMode.entries.forEach { tabMode ->
                val selected = tabMode == activeMode
                val bgColor by animateColorAsState(
                    targetValue = if (selected) StudioColors.Accent else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tab_bg"
                )
                val tag = when (tabMode) {
                    TutorialsTabMode.TOOLS -> "tutorials_mode_tools"
                    TutorialsTabMode.PROMPTS -> "tutorials_mode_prompts"
                    TutorialsTabMode.VIDEO -> "tutorials_mode_video"
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .clickable { onSelectMode(tabMode) }
                        .padding(vertical = 11.dp, horizontal = 10.dp)
                        .testTag(tag),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tabMode.icon,
                        contentDescription = null,
                        tint = if (selected) StudioColors.AccentOn else StudioColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tabMode.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) StudioColors.AccentOn else StudioColors.TextSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolQuickJumpRail(
    tools: List<AiToolTutorial>,
    activeToolId: String,
    completedToolIds: Set<String>,
    onSelectTool: (toolId: String, index: Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "TAP ANY APP BELOW TO READ ITS BEGINNER GUIDE",
            style = MaterialTheme.typography.labelSmall,
            color = StudioColors.TextKicker
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(tools, key = { _, t -> "jump_${t.id}" }) { index, tool ->
                val style = toolVisualStyle(tool.id)
                val selected = tool.id == activeToolId
                val completed = completedToolIds.contains(tool.id)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) style.accent.copy(alpha = 0.16f) else StudioColors.Panel,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) style.accent else StudioColors.BorderLine
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTool(tool.id, index) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (completed) Icons.Rounded.CheckCircle else style.icon,
                            contentDescription = null,
                            tint = if (completed) StudioColors.SuccessAccent else style.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = style.shortName,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (selected) StudioColors.TextPrimary else StudioColors.TextSoft
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiToolTutorialCard(
    tool: AiToolTutorial,
    stepNumber: Int,
    expanded: Boolean,
    isCompleted: Boolean,
    hasNextTool: Boolean,
    isRecentlyCopied: Boolean,
    onToggleExpand: () -> Unit,
    onToggleComplete: () -> Unit,
    onCopyStarterPrompt: () -> Unit,
    onShareStarterPrompt: () -> Unit
) {
    val style = toolVisualStyle(tool.id)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            width = if (expanded) 1.4.dp else 1.dp,
            color = when {
                isCompleted -> StudioColors.SuccessAccent.copy(alpha = 0.55f)
                expanded -> style.accent.copy(alpha = 0.65f)
                else -> StudioColors.BorderLine
            }
        ),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            style.accent.copy(alpha = if (expanded) 0.08f else 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp)
                    .testTag("tutorial_tool_header_${tool.id}"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(style.accent.copy(alpha = 0.16f))
                        .border(1.dp, style.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = null,
                        tint = style.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "TOOL 0$stepNumber",
                            style = MaterialTheme.typography.labelSmall,
                            color = style.accent
                        )
                        if (isCompleted) {
                            Surface(
                                shape = CircleShape,
                                color = StudioColors.SuccessTint
                            ) {
                                Text(
                                    text = "COMPLETED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = StudioColors.SuccessAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "· ${tool.badge}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = StudioColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = tool.toolName,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = tool.nickname,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = style.accent
                    )
                }

                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse ${tool.toolName}" else "Expand ${tool.toolName}",
                        tint = style.accent
                    )
                }
            }

            if (!expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tool.eli5Analogy,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = StudioColors.TextSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioColors.SurfaceInset)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(style.accent)
                        )
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "IMAGINE IT LIKE THIS",
                                style = MaterialTheme.typography.labelSmall,
                                color = style.accent
                            )
                            Text(
                                text = tool.eli5Analogy,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                ),
                                color = StudioColors.TextPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.CardBackground)
                            .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "WHERE TO OPEN IT ON YOUR PHONE",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextKicker
                            )
                            Text(
                                text = tool.whereToFind,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = tool.costNote,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                color = style.accent
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.CardBackground)
                            .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "BEST FOR",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextKicker
                            )
                            Text(
                                text = tool.bestFor,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = StudioColors.TextSoft
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DO THIS STEP BY STEP ON YOUR PHONE",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextKicker
                        )
                        Spacer(modifier = Modifier.height(2.dp))

                        tool.steps.forEachIndexed { idx, step ->
                            val isLast = idx == tool.steps.lastIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(style.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = StudioColors.AccentOn
                                        )
                                    }
                                    if (!isLast) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .weight(1f)
                                                .padding(vertical = 3.dp)
                                                .background(style.accent.copy(alpha = 0.28f))
                                        )
                                    }
                                }
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = StudioColors.TextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = if (isLast) 0.dp else 10.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = style.accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, style.accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = style.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "MAGIC RULE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.accent
                                )
                                Text(
                                    text = tool.kidTip,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp
                                    ),
                                    color = StudioColors.TextPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.SurfaceInset,
                        border = BorderStroke(1.dp, StudioColors.BorderLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = style.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "READY-MADE SENTENCE TO COPY & PASTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.TextKicker
                                )
                            }
                            Text(
                                text = "\"${tool.starterPrompt}\"",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = StudioColors.TextSoft
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CopyPromptButton(
                                    label = "Copy practice words",
                                    copied = isRecentlyCopied,
                                    accentColor = style.accent,
                                    onClick = onCopyStarterPrompt,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("copy_starter_${tool.id}")
                                )
                                OutlinedButton(
                                    onClick = onShareStarterPrompt,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_starter_${tool.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share starter prompt",
                                        tint = StudioColors.TextSoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Lesson completion control for Certificate progress
                    OutlinedButton(
                        onClick = onToggleComplete,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCompleted) StudioColors.SuccessAccent else style.accent
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isCompleted) {
                                StudioColors.SuccessTint
                            } else {
                                style.accent.copy(alpha = 0.12f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("complete_lesson_${tool.id}")
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = if (isCompleted) StudioColors.SuccessAccent else style.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isCompleted -> "Lesson Completed ✓ (Tap to undo)"
                                hasNextTool -> "Mark Lesson Complete & Next"
                                else -> "Mark Final Lesson Complete"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCompleted) StudioColors.SuccessAccent else StudioColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptFilterHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: PromptCategory,
    onSelectCategory: (PromptCategory) -> Unit,
    showSavedOnly: Boolean,
    savedCount: Int,
    onToggleSavedOnly: () -> Unit,
    filteredCount: Int,
    totalCount: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioColors.AccentTintSoft,
            border = BorderStroke(1.dp, StudioColors.AccentBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "How to use any card: Tap 'Copy words' -> Open Gemini or ChatGPT -> Pick your photo -> Press & hold in the typing box -> Tap Paste -> Send!",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    ),
                    color = StudioColors.TextSoft
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    text = "Search (e.g., selfie, shop, old photo, sunset…)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = StudioColors.TextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = StudioColors.Accent
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear prompt search",
                            tint = StudioColors.TextMuted
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = StudioColors.Panel,
                unfocusedContainerColor = StudioColors.Panel,
                focusedBorderColor = StudioColors.Accent,
                unfocusedBorderColor = StudioColors.BorderLine,
                focusedTextColor = StudioColors.TextPrimary,
                unfocusedTextColor = StudioColors.TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prompts_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "filter_saved") {
                Surface(
                    shape = CircleShape,
                    color = if (showSavedOnly) StudioColors.ToolMidjourney.copy(alpha = 0.16f) else StudioColors.CountPillBg,
                    border = BorderStroke(
                        1.dp,
                        if (showSavedOnly) StudioColors.ToolMidjourney else StudioColors.BorderLine
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onToggleSavedOnly)
                        .testTag("prompt_category_saved")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (showSavedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (showSavedOnly) StudioColors.ToolMidjourney else StudioColors.TextSoft,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Saved ($savedCount)",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (showSavedOnly) StudioColors.ToolMidjourney else StudioColors.TextSoft
                        )
                    }
                }
            }

            items(PromptCategory.entries, key = { it.name }) { category ->
                val active = category == selectedCategory
                val accent = categoryAccent(category)
                Surface(
                    shape = CircleShape,
                    color = if (active) accent.copy(alpha = 0.16f) else StudioColors.CountPillBg,
                    border = BorderStroke(
                        1.dp,
                        if (active) accent else StudioColors.BorderLine
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectCategory(category) }
                        .testTag("prompt_category_${category.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = categoryIcon(category),
                            contentDescription = null,
                            tint = if (active) accent else StudioColors.TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (active) StudioColors.TextPrimary else StudioColors.TextSoft
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Showing $filteredCount of $totalCount ready sentences",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = StudioColors.TextMuted
            )
            if (searchQuery.isNotBlank() || selectedCategory != PromptCategory.ALL || showSavedOnly) {
                TextButton(
                    onClick = {
                        onSearchQueryChange("")
                        onSelectCategory(PromptCategory.ALL)
                        if (showSavedOnly) onToggleSavedOnly()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = "Reset filters",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.Accent
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageEditPromptCard(
    prompt: ImageEditPrompt,
    isExpanded: Boolean,
    isSaved: Boolean,
    isRecentlyCopied: Boolean,
    onToggleExpand: () -> Unit,
    onToggleSave: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val accent = categoryAccent(prompt.category)
    val catIcon = remember(prompt.category) { categoryIcon(prompt.category) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            width = if (isExpanded) 1.3.dp else 1.dp,
            color = if (isExpanded) accent.copy(alpha = 0.55f) else StudioColors.BorderLine
        ),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = catIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = prompt.category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = accent
                            )
                        }
                    }

                    Text(
                        text = prompt.recommendedTool,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = StudioColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove ${prompt.title} from saved" else "Save ${prompt.title}",
                        tint = if (isSaved) StudioColors.ToolMidjourney else StudioColors.TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = prompt.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = StudioColors.TextPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = prompt.eli5Summary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                ),
                color = StudioColors.TextSoft
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.SurfaceInset)
                    .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(accent.copy(alpha = 0.85f))
                )
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = prompt.promptText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        ),
                        color = StudioColors.TextPrimary,
                        maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isExpanded) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap card to read full sentence",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CopyPromptButton(
                    label = "Copy words",
                    copied = isRecentlyCopied,
                    accentColor = StudioColors.Accent,
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_prompt_${prompt.id}")
                )
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_prompt_${prompt.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share ${prompt.title}",
                        tint = StudioColors.TextSoft,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CopyPromptButton(
    label: String,
    copied: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (copied) StudioColors.SuccessAccent else accentColor,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "copy_btn_bg"
    )
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = StudioColors.AccentOn
        ),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = modifier.height(48.dp)
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "copy_btn_content"
        ) { isCopied ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = if (isCopied) "Copied! Go paste it" else label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyPromptsCard(
    searchQuery: String,
    showSavedOnly: Boolean,
    onReset: () -> Unit
) {
    StudioPanelCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StudioColors.AccentTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (showSavedOnly) Icons.Rounded.BookmarkBorder else Icons.Rounded.Search,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = if (showSavedOnly && searchQuery.isBlank()) {
                    "No saved prompts yet"
                } else {
                    "No matching prompts found"
                },
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (showSavedOnly && searchQuery.isBlank()) {
                    "Tap the bookmark icon on any prompt card to keep your favorites handy."
                } else {
                    "Nothing matched \"$searchQuery\". Reset filters to browse all 24 editing prompts."
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                ),
                color = StudioColors.TextMuted,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onReset,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioColors.AccentBorder),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Show all 24 prompts",
                    style = MaterialTheme.typography.labelLarge,
                    color = StudioColors.Accent
                )
            }
        }
    }
}
