package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.VideoEditPrompt
import com.example.model.VideoPromptCategory
import com.example.ui.theme.StudioColors

@Composable
internal fun VideoAiIntroCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.AccentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.AccentTint,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = StudioColors.Accent,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Video Tools (Beginner Track)",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = "4 easy apps + 8 ready video sentences",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.Accent
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Generate short MP4 clips with plain everyday sentences, save them to your phone, then open OvaAI Studio to color-match them with your photos and optionally mute noisy background sound. Your 5-module Photo AI certificate progress stays unchanged.",
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextSoft
            )
        }
    }
}

@Composable
internal fun VideoPromptCategoryBar(
    selectedCategory: VideoPromptCategory,
    onSelectCategory: (VideoPromptCategory) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Ready-Made Video Sentences",
            style = MaterialTheme.typography.titleSmall,
            color = StudioColors.TextPrimary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VideoPromptCategory.entries) { category ->
                val selected = category == selectedCategory
                Surface(
                    shape = CircleShape,
                    color = if (selected) StudioColors.Accent else StudioColors.CountPillBg,
                    border = BorderStroke(
                        1.dp,
                        if (selected) StudioColors.Accent else StudioColors.BorderLine
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onSelectCategory(category) }
                        .testTag("video_category_${category.name.lowercase()}")
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = if (selected) StudioColors.AccentOn else StudioColors.TextSoft,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun VideoPromptCard(
    prompt: VideoEditPrompt,
    isExpanded: Boolean,
    isRecentlyCopied: Boolean,
    onToggleExpand: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            1.dp,
            if (isExpanded) StudioColors.AccentActiveBorder else StudioColors.BorderLine
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_prompt_card_${prompt.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prompt.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${prompt.category.label} · ${prompt.recommendedTool}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.Accent
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse video prompt" else "Expand video prompt",
                    tint = StudioColors.TextMuted
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = prompt.eli5Summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceInset,
                        border = BorderStroke(1.dp, StudioColors.BorderLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = prompt.promptText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 19.sp
                            ),
                            color = StudioColors.TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCopy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecentlyCopied) StudioColors.SuccessAccent else StudioColors.Accent,
                                contentColor = StudioColors.AccentOn
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("copy_video_prompt_${prompt.id}")
                        ) {
                            Icon(
                                imageVector = if (isRecentlyCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isRecentlyCopied) "Copied!" else "Copy words")
                        }
                        OutlinedButton(
                            onClick = onShare,
                            border = BorderStroke(1.dp, StudioColors.BorderLine),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("share_video_prompt_${prompt.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share prompt",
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
