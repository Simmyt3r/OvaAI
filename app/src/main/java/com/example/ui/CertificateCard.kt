package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AiToolTutorial
import com.example.processing.CertificateData
import com.example.ui.theme.StudioColors

@Composable
fun CourseProgressAndCertificateCard(
    tools: List<AiToolTutorial>,
    completedToolIds: Set<String>,
    isSignedIn: Boolean,
    certificateData: CertificateData?,
    isExportingCertificate: Boolean,
    onJumpToTool: (toolId: String, index: Int) -> Unit,
    onRequestSignIn: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSaveImage: () -> Unit,
    onSharePdf: () -> Unit
) {
    val totalCount = tools.size.coerceAtLeast(1)
    val completedCount = completedToolIds.size.coerceIn(0, totalCount)
    val allCompleted = completedCount == totalCount
    val progressFraction by animateFloatAsState(
        targetValue = completedCount.toFloat() / totalCount.toFloat(),
        label = "course_progress"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            width = if (allCompleted) 1.5.dp else 1.dp,
            color = if (allCompleted) StudioColors.ToolMidjourney.copy(alpha = 0.7f) else StudioColors.BorderLine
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
                            if (allCompleted) {
                                StudioColors.ToolMidjourney.copy(alpha = 0.08f)
                            } else {
                                StudioColors.AccentTintSoft
                            },
                            StudioColors.Panel
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (allCompleted) {
                                    StudioColors.ToolMidjourney.copy(alpha = 0.16f)
                                } else {
                                    StudioColors.AccentTint
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = if (allCompleted) StudioColors.ToolMidjourney else StudioColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "AI EDITING CERTIFICATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allCompleted) StudioColors.ToolMidjourney else StudioColors.TextKicker
                        )
                        Text(
                            text = if (allCompleted) {
                                "All 5 lessons complete!"
                            } else {
                                "$completedCount of $totalCount lessons completed"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.TextPrimary
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (allCompleted) {
                        StudioColors.SuccessTint
                    } else {
                        StudioColors.CountPillBg
                    }
                ) {
                    Text(
                        text = "${((completedCount * 100f) / totalCount).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (allCompleted) StudioColors.SuccessAccent else StudioColors.CountPillText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(StudioColors.ProgressTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = if (allCompleted) {
                                    listOf(StudioColors.ToolMidjourney, StudioColors.SuccessAccent)
                                } else {
                                    listOf(StudioColors.AccentMid, StudioColors.AccentBright)
                                }
                            )
                        )
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tools, key = { _, t -> "cert_step_${t.id}" }) { index, tool ->
                    val done = completedToolIds.contains(tool.id)
                    val shortLabel = when (tool.id) {
                        "gemini" -> "Gemini"
                        "chatgpt" -> "ChatGPT"
                        "midjourney" -> "Midjourney"
                        "firefly" -> "Firefly"
                        else -> "Ideogram"
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (done) StudioColors.SuccessTint else StudioColors.SurfaceInset,
                        border = BorderStroke(
                            1.dp,
                            if (done) StudioColors.SuccessAccent.copy(alpha = 0.5f) else StudioColors.BorderLine
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onJumpToTool(tool.id, index) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = StudioColors.SuccessAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = if (done) StudioColors.SuccessAccent else StudioColors.TextSoft
                            )
                        }
                    }
                }
            }

            if (!allCompleted) {
                Text(
                    text = if (isSignedIn) {
                        "Read each of the 5 easy app guides below and tap \"Mark Lesson Complete\" at the bottom of each card to unlock your certificate."
                    } else {
                        "No sign-up or tech skills needed! Read the 5 easy guides below, then sign in with Google at the end to save your personalized certificate."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    ),
                    color = StudioColors.TextSoft
                )
            } else if (!isSignedIn) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioColors.SurfaceInset,
                    border = BorderStroke(1.dp, StudioColors.ToolMidjourney.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = StudioColors.ToolMidjourney,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Certificate ready — sign in to claim & save",
                                style = MaterialTheme.typography.titleSmall,
                                color = StudioColors.TextPrimary
                            )
                        }
                        Text(
                            text = "Tap the button below to sign in with your Google account. We will put your name on your certificate so you can save it as a printable file or a photo to share on WhatsApp.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            ),
                            color = StudioColors.TextSoft
                        )
                        Button(
                            onClick = onRequestSignIn,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioColors.Accent,
                                contentColor = StudioColors.AccentOn
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("certificate_sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sign in to Download Certificate",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else if (certificateData != null) {
                // Live certificate preview for signed-in graduates
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StudioColors.Background,
                    border = BorderStroke(1.5.dp, StudioColors.ToolMidjourney.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_ovaai_logo_1796459548282),
                            contentDescription = stringResource(R.string.logo_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, StudioColors.AccentBorder, CircleShape)
                        )
                        Text(
                            text = "CERTIFICATE OF COMPLETION",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.Accent
                        )
                        Text(
                            text = certificateData.recipientName,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                            color = StudioColors.ToolMidjourney,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "AI Photo Editing & Prompt Engineering · 5 Core Tools",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = StudioColors.TextSoft,
                            textAlign = TextAlign.Center
                        )
                        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = certificateData.issuedDateText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextPrimary
                                )
                                Text(
                                    text = certificateData.certificateId,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                    color = StudioColors.TextMuted
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.silabs_logo),
                                    contentDescription = stringResource(R.string.parent_logo_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, StudioColors.BorderLine, CircleShape)
                                )
                                Text(
                                    text = "SiLab & Co.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioColors.TextSoft
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadPdf,
                        enabled = !isExportingCertificate,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioColors.ToolMidjourney,
                            contentColor = StudioColors.AccentOn
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_certificate_pdf")
                    ) {
                        if (isExportingCertificate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = StudioColors.AccentOn
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Save File (PDF)",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onSaveImage,
                        enabled = !isExportingCertificate,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioColors.AccentBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_certificate_png")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Save Picture",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onSharePdf,
                        enabled = !isExportingCertificate,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioColors.BorderLine),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("share_certificate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share certificate PDF",
                            tint = StudioColors.TextSoft,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
