package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.ui.theme.StudioColors
import com.google.firebase.auth.FirebaseUser

@Composable
fun AuthScreen(
    onAuthSuccess: (FirebaseUser) -> Unit,
    onExploreTutorials: (() -> Unit)? = null,
    useEmbeddedContainer: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val baseModifier = if (useEmbeddedContainer) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        StudioColors.TopGlow,
                        StudioColors.Background.copy(alpha = 0f)
                    ),
                    endY = 760f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    }

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_ovaai_logo_1796459548282),
                            contentDescription = stringResource(R.string.logo_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .border(
                                    1.5.dp,
                                    StudioColors.AccentBorder,
                                    CircleShape
                                )
                        )
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    append(stringResource(R.string.brand_first))
                                    withStyle(SpanStyle(color = StudioColors.Accent)) {
                                        append(stringResource(R.string.brand_second))
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.brand_caption),
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.TextKicker
                            )
                        }
                    }

                    ThemeToggleButton(showLabel = true)
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = buildAnnotatedString {
                        append(stringResource(R.string.hero_title_line1))
                        append("\n")
                        withStyle(SpanStyle(color = StudioColors.Accent)) {
                            append(stringResource(R.string.hero_title_line2))
                        }
                    },
                    style = MaterialTheme.typography.displayLarge,
                    color = StudioColors.TextPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.auth_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.TextSoft
                )

                Spacer(modifier = Modifier.height(22.dp))

                StudioPanelCard {
                    AuthBenefitRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "On-device batch filtering",
                        subtitle = "Your photos are edited locally on your phone with 7 studio presets."
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AuthBenefitRow(
                        icon = Icons.Rounded.AutoFixHigh,
                        title = stringResource(R.string.auth_benefit_ai_label_title),
                        subtitle = stringResource(R.string.auth_benefit_ai_label_subtitle)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AuthBenefitRow(
                        icon = Icons.Rounded.History,
                        title = "Synced edit history",
                        subtitle = "Revisit past batches and reapply your favorite looks in one tap."
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    AuthBenefitRow(
                        icon = Icons.Rounded.WorkspacePremium,
                        title = "Flexible plans & AI Certificate",
                        subtitle = "Learn AI photo editing free anytime, then sign in to download your certificate or upgrade."
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SkippedBg.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StudioColors.SkippedBg.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioColors.SkippedBg,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { user ->
                                isLoading = false
                                onAuthSuccess(user)
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            onAuthCancelled = {
                                isLoading = false
                            },
                            scope = scope
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioColors.Accent,
                        contentColor = StudioColors.AccentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = StudioColors.AccentOn,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Signing in…",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.auth_cta_google),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (onExploreTutorials != null) {
                    OutlinedButton(
                        onClick = onExploreTutorials,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StudioColors.AccentBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = StudioColors.AccentTintSoft,
                            contentColor = StudioColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("guest_learn_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        Text(
                            text = stringResource(R.string.guest_learn_ai_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioColors.TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ParentCompanyBadge(
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AuthBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioColors.AccentTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StudioColors.Accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = StudioColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = StudioColors.TextMuted
            )
        }
    }
}
