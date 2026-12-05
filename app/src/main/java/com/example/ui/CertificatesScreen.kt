package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AiToolTutorial
import com.example.model.AiTutorialsCatalog
import com.example.processing.ModuleCertificateData
import com.example.ui.theme.StudioColors

@Composable
private fun moduleAccentColor(moduleId: String): Color = when (moduleId) {
    "gemini" -> StudioColors.ToolGemini
    "chatgpt" -> StudioColors.ToolChatGpt
    "midjourney" -> StudioColors.ToolMidjourney
    "firefly" -> StudioColors.ToolFirefly
    "ideogram_flux" -> StudioColors.ToolIdeogram
    else -> StudioColors.ToolMidjourney
}

private fun moduleIcon(moduleId: String): ImageVector = when (moduleId) {
    "gemini" -> Icons.Rounded.AutoAwesome
    "chatgpt" -> Icons.Rounded.ChatBubbleOutline
    "midjourney" -> Icons.Rounded.Palette
    "firefly" -> Icons.Rounded.AutoFixHigh
    "ideogram_flux" -> Icons.Rounded.TextFields
    else -> Icons.Rounded.WorkspacePremium
}

@Composable
fun CertificatesScreen(
    recipientName: String,
    recipientEmail: String,
    completedCertificates: List<ModuleCertificateData>,
    masterCertificate: ModuleCertificateData?,
    remainingTools: List<AiToolTutorial>,
    exportingModuleId: String?,
    onDownloadPdf: (ModuleCertificateData) -> Unit,
    onSavePng: (ModuleCertificateData) -> Unit,
    onSharePdf: (ModuleCertificateData) -> Unit,
    onCopyVerificationId: (String) -> Unit,
    onOpenModuleLesson: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val totalModules = AiTutorialsCatalog.toolTutorials.size.coerceAtLeast(1)
    val earnedCount = completedCertificates.size

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 16.dp

        LazyColumn(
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
            item(key = "certs_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VERIFIED CREDENTIALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextKicker
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "My Certificates",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                            color = StudioColors.TextPrimary
                        )
                    }
                    ThemeToggleButton()
                }
            }

            item(key = "certs_summary") {
                CertificatesSummaryCard(
                    recipientName = recipientName,
                    recipientEmail = recipientEmail,
                    earnedCount = earnedCount,
                    totalCount = totalModules,
                    masterUnlocked = masterCertificate != null
                )
            }

            if (masterCertificate != null) {
                item(key = "certs_master_header") {
                    Text(
                        text = "MASTER COURSE CREDENTIAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.ToolMidjourney
                    )
                }

                item(key = "certs_master_card") {
                    ModuleCertificateCredentialCard(
                        certificate = masterCertificate,
                        isExporting = exportingModuleId == masterCertificate.moduleId,
                        onCopyId = {
                            clipboardManager.setText(AnnotatedString(masterCertificate.verificationId))
                            onCopyVerificationId(masterCertificate.verificationId)
                        },
                        onDownloadPdf = { onDownloadPdf(masterCertificate) },
                        onSavePng = { onSavePng(masterCertificate) },
                        onSharePdf = { onSharePdf(masterCertificate) }
                    )
                }
            } else {
                item(key = "certs_master_locked") {
                    MasterCertificateLockedCard(
                        earnedCount = earnedCount,
                        totalCount = totalModules
                    )
                }
            }

            item(key = "certs_modules_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COMPLETED LEARNING MODULES",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                    Text(
                        text = "$earnedCount earned",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (earnedCount > 0) StudioColors.SuccessAccent else StudioColors.TextMuted
                    )
                }
            }

            if (completedCertificates.isEmpty()) {
                item(key = "certs_empty") {
                    EmptyCertificatesCard(
                        onStartLearning = {
                            val firstId = remainingTools.firstOrNull()?.id
                                ?: AiTutorialsCatalog.toolTutorials.first().id
                            onOpenModuleLesson(firstId)
                        }
                    )
                }
            } else {
                items(
                    items = completedCertificates,
                    key = { "earned_${it.moduleId}" }
                ) { certificate ->
                    ModuleCertificateCredentialCard(
                        certificate = certificate,
                        isExporting = exportingModuleId == certificate.moduleId,
                        onCopyId = {
                            clipboardManager.setText(AnnotatedString(certificate.verificationId))
                            onCopyVerificationId(certificate.verificationId)
                        },
                        onDownloadPdf = { onDownloadPdf(certificate) },
                        onSavePng = { onSavePng(certificate) },
                        onSharePdf = { onSharePdf(certificate) }
                    )
                }
            }

            if (remainingTools.isNotEmpty()) {
                item(key = "certs_remaining_header") {
                    Text(
                        text = "MORE MODULES TO UNLOCK (${remainingTools.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextKicker
                    )
                }

                items(
                    items = remainingTools,
                    key = { "remaining_${it.id}" }
                ) { tool ->
                    RemainingModuleCard(
                        tool = tool,
                        onOpenLesson = { onOpenModuleLesson(tool.id) }
                    )
                }
            }

            item(key = "certs_footer") {
                ParentCompanyBadge(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun CertificatesSummaryCard(
    recipientName: String,
    recipientEmail: String,
    earnedCount: Int,
    totalCount: Int,
    masterUnlocked: Boolean
) {
    val progress by animateFloatAsState(
        targetValue = (earnedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f),
        label = "certs_summary_progress"
    )

    StudioPanelCard {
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
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (masterUnlocked) {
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
                        tint = if (masterUnlocked) StudioColors.ToolMidjourney else StudioColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "$earnedCount of $totalCount Modules Certified",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioColors.TextPrimary
                    )
                    Text(
                        text = if (recipientEmail.isNotBlank()) {
                            "$recipientName · $recipientEmail"
                        } else {
                            recipientName
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = if (masterUnlocked) StudioColors.SuccessTint else StudioColors.CountPillBg
            ) {
                Text(
                    text = if (masterUnlocked) "MASTER" else "$earnedCount/$totalCount",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (masterUnlocked) StudioColors.SuccessAccent else StudioColors.CountPillText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(StudioColors.ProgressTrack)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = if (masterUnlocked) {
                                listOf(StudioColors.ToolMidjourney, StudioColors.SuccessAccent)
                            } else {
                                listOf(StudioColors.AccentMid, StudioColors.AccentBright)
                            }
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Every completed learning module unlocks a personalized certificate with its own unique verification ID that you can download as a printable PDF or image.",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = StudioColors.TextSoft
        )
    }
}

@Composable
private fun ModuleCertificateCredentialCard(
    certificate: ModuleCertificateData,
    isExporting: Boolean,
    onCopyId: () -> Unit,
    onDownloadPdf: () -> Unit,
    onSavePng: () -> Unit,
    onSharePdf: () -> Unit
) {
    val accent = moduleAccentColor(certificate.moduleId)
    val icon = moduleIcon(certificate.moduleId)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StudioColors.Panel,
        border = BorderStroke(
            width = if (certificate.isMasterCertificate) 1.5.dp else 1.2.dp,
            color = accent.copy(alpha = 0.6f)
        ),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("certificate_card_${certificate.moduleId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.08f),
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
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (certificate.isMasterCertificate) {
                                "MASTER CERTIFICATE"
                            } else {
                                "MODULE CERTIFICATE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = certificate.moduleTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.TextPrimary
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = StudioColors.SuccessTint
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = StudioColors.SuccessAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "VERIFIED",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = StudioColors.SuccessAccent
                        )
                    }
                }
            }

            // Diploma preview strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioColors.CardBackground,
                border = BorderStroke(1.dp, StudioColors.BorderLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AWARDED TO",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = StudioColors.TextKicker
                            )
                            Text(
                                text = certificate.recipientName,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                color = StudioColors.ToolMidjourney
                            )
                        }
                        Image(
                            painter = painterResource(id = R.drawable.img_ovaai_logo_1796459548282),
                            contentDescription = stringResource(R.string.logo_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .border(1.dp, StudioColors.AccentBorder, CircleShape)
                        )
                    }

                    Text(
                        text = certificate.skillsSummary,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = StudioColors.TextSoft
                    )

                    HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "COMPLETED ON",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = StudioColors.TextKicker
                            )
                            Text(
                                text = certificate.issuedDateText,
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.TextPrimary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StudioColors.SurfaceInset,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onCopyId)
                                .testTag("copy_cert_id_${certificate.moduleId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "VERIFICATION ID",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = StudioColors.TextKicker
                                    )
                                    Text(
                                        text = certificate.verificationId,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        ),
                                        color = accent
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy verification ID",
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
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
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = StudioColors.AccentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("download_module_pdf_${certificate.moduleId}")
                ) {
                    if (isExporting) {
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
                        text = "Download PDF",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onSavePng,
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioColors.AccentBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("download_module_png_${certificate.moduleId}")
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
                    enabled = !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioColors.BorderLine),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_module_pdf_${certificate.moduleId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share ${certificate.moduleTitle} certificate PDF",
                        tint = StudioColors.TextSoft,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterCertificateLockedCard(
    earnedCount: Int,
    totalCount: Int
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceInset,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.CountPillBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = StudioColors.ToolMidjourney,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Master Course Certificate ($earnedCount/$totalCount)",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = "Complete all $totalCount AI tool modules to unlock your Master AI Photo Editing Certificate.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = StudioColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun EmptyCertificatesCard(
    onStartLearning: () -> Unit
) {
    StudioPanelCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(StudioColors.AccentTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = StudioColors.Accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "No completed module certificates yet",
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Open any lesson in Learn AI and tap \"Mark Lesson Complete\" to earn your first verified PDF certificate.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                ),
                color = StudioColors.TextMuted,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onStartLearning,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Accent,
                    contentColor = StudioColors.AccentOn
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("certificates_start_learning_button")
            ) {
                Text(
                    text = "Open Learn AI Modules",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RemainingModuleCard(
    tool: AiToolTutorial,
    onOpenLesson: () -> Unit
) {
    val accent = moduleAccentColor(tool.id)
    val icon = moduleIcon(tool.id)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.Panel,
        border = BorderStroke(1.dp, StudioColors.BorderLine),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenLesson)
            .testTag("unlock_module_${tool.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.toolName,
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioColors.TextPrimary
                )
                Text(
                    text = tool.nickname,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenLesson,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Learn",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
    }
}
