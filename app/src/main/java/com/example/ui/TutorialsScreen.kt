package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AiToolTutorial
import com.example.model.AiTutorialsCatalog
import com.example.model.ImageEditPrompt
import com.example.model.PromptCategory
import com.example.ui.theme.StudioColors

private enum class TutorialsTabMode(val label: String) {
    TOOLS("5 AI Tools (ELI5)"),
    PROMPTS("24 Edit Prompts")
}

@Composable
fun TutorialsScreen(
    onCopyPromptSuccess: (String) -> Unit,
    onSharePrompt: (String, String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var mode by rememberSaveable { mutableStateOf(TutorialsTabMode.TOOLS) }
    var selectedCategory by rememberSaveable { mutableStateOf(PromptCategory.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var expandedToolId by rememberSaveable { mutableStateOf(AiTutorialsCatalog.toolTutorials.first().id) }

    val filteredPrompts = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        AiTutorialsCatalog.editingPrompts.filter { prompt ->
            val categoryMatch = selectedCategory == PromptCategory.ALL || prompt.category == selectedCategory
            val queryMatch = q.isEmpty() ||
                prompt.title.lowercase().contains(q) ||
                prompt.eli5Summary.lowercase().contains(q) ||
                prompt.promptText.lowercase().contains(q) ||
                prompt.recommendedTool.lowercase().contains(q)
            categoryMatch && queryMatch
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 18.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 18.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "tutorials_header") {
                Column {
                    Text(
                        text = "OVAAI PHOTO SCHOOL · EXPLAINED LIKE YOU'RE 5",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "AI Photo Tutorials & Prompts",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                        color = StudioColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StudioColors.AccentTint,
                        border = BorderStroke(1.dp, StudioColors.AccentBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "How AI draws & edits pictures (the 5-year-old version)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StudioColors.TextPrimary
                                )
                                Text(
                                    text = "Think of an AI tool like a friendly painter with a magic paintbrush. You tell it in simple words what to paint or fix — and when it finishes, bring the photos to OvaAI Studio to color-match the whole batch at once!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioColors.TextSoft
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tutorials_mode_toggle") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                            val selected = tabMode == mode
                            val tag = if (tabMode == TutorialsTabMode.TOOLS) {
                                "tutorials_mode_tools"
                            } else {
                                "tutorials_mode_prompts"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) StudioColors.Accent else Color.Transparent)
                                    .clickable { mode = tabMode }
                                    .padding(vertical = 10.dp, horizontal = 8.dp)
                                    .testTag(tag),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tabMode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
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

            if (mode == TutorialsTabMode.TOOLS) {
                items(
                    items = AiTutorialsCatalog.toolTutorials,
                    key = { it.id }
                ) { tool ->
                    AiToolTutorialCard(
                        tool = tool,
                        expanded = expandedToolId == tool.id,
                        onToggleExpand = {
                            expandedToolId = if (expandedToolId == tool.id) "" else tool.id
                        },
                        onCopyStarterPrompt = {
                            clipboardManager.setText(AnnotatedString(tool.starterPrompt))
                            onCopyPromptSuccess("Copied ${tool.toolName} starter prompt!")
                        },
                        onShareStarterPrompt = {
                            onSharePrompt("${tool.toolName} Starter Prompt", tool.starterPrompt)
                        }
                    )
                }
            } else {
                item(key = "prompts_filter_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = { Text("Search 24 prompts (portrait, product, restore…)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = StudioColors.TextMuted
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear prompt search",
                                            tint = StudioColors.TextMuted
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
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
                            items(PromptCategory.entries, key = { it.name }) { category ->
                                val active = category == selectedCategory
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) StudioColors.AccentTint else StudioColors.CountPillBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) StudioColors.AccentActiveBorder else StudioColors.BorderLine
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { selectedCategory = category }
                                        .testTag("prompt_category_${category.name.lowercase()}")
                                ) {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) StudioColors.Accent else StudioColors.TextSoft,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Showing ${filteredPrompts.size} of ${AiTutorialsCatalog.editingPrompts.size} image editing prompts",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextMuted
                        )
                    }
                }

                if (filteredPrompts.isEmpty()) {
                    item(key = "prompts_empty") {
                        StudioPanelCard {
                            Text(
                                text = "No prompts matched \"$searchQuery\". Try clearing the search or picking All (24).",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredPrompts,
                        key = { it.id }
                    ) { prompt ->
                        ImageEditPromptCard(
                            prompt = prompt,
                            onCopy = {
                                clipboardManager.setText(AnnotatedString(prompt.promptText))
                                onCopyPromptSuccess("Copied \"${prompt.title}\" prompt!")
                            },
                            onShare = {
                                onSharePrompt("OvaAI Prompt · ${prompt.title}", prompt.promptText)
                            }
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
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCopyStarterPrompt: () -> Unit,
    onShareStarterPrompt: () -> Unit
) {
    StudioPanelCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpand)
                .padding(vertical = 2.dp)
                .testTag("tutorial_tool_header_${tool.id}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = StudioColors.AccentTint,
                    border = BorderStroke(1.dp, StudioColors.AccentBorder)
                ) {
                    Text(
                        text = tool.badge.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = StudioColors.Accent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tool.toolName,
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = tool.nickname,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.Accent
                )
            }
            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse ${tool.toolName}" else "Expand ${tool.toolName}",
                    tint = StudioColors.Accent
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioColors.SurfaceInset,
            border = BorderStroke(1.dp, StudioColors.BorderLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "IMAGINE IT LIKE THIS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = StudioColors.TextKicker
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tool.eli5Analogy,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextPrimary
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Best for: ${tool.bestFor}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextSoft
                )

                Text(
                    text = "EASY 1-2-3-4 STEPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioColors.TextKicker
                )

                tool.steps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(StudioColors.Accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = StudioColors.AccentOn
                            )
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.AccentTint,
                    border = BorderStroke(1.dp, StudioColors.AccentBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(11.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Magic Rule: ${tool.kidTip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.SurfaceInset,
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = StudioColors.Accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "TRY THIS STARTER PROMPT",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = StudioColors.TextKicker
                            )
                        }
                        Text(
                            text = "\"${tool.starterPrompt}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.TextSoft
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onCopyStarterPrompt,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.Accent,
                                    contentColor = StudioColors.AccentOn
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_starter_${tool.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy prompt", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onShareStarterPrompt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StudioColors.BorderLine),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("share_starter_${tool.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share starter prompt",
                                    tint = StudioColors.TextSoft,
                                    modifier = Modifier.size(16.dp)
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
private fun ImageEditPromptCard(
    prompt: ImageEditPrompt,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    StudioPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = StudioColors.AccentTint
            ) {
                Text(
                    text = prompt.category.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = StudioColors.Accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = prompt.recommendedTool,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = StudioColors.TextMuted
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = prompt.title,
            style = MaterialTheme.typography.titleMedium,
            color = StudioColors.TextPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "What it does: ${prompt.eli5Summary}",
            style = MaterialTheme.typography.bodySmall,
            color = StudioColors.TextSoft
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioColors.SurfaceInset,
            border = BorderStroke(1.dp, StudioColors.BorderLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = prompt.promptText,
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextPrimary,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCopy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Accent,
                    contentColor = StudioColors.AccentOn
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("copy_prompt_${prompt.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy edit prompt", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioColors.BorderLine),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("share_prompt_${prompt.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share ${prompt.title}",
                    tint = StudioColors.TextSoft,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
