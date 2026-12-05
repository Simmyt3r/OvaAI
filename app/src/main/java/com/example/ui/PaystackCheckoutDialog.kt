package com.example.ui

import android.annotation.SuppressLint
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PaystackCheckoutState
import com.example.paystack.PaystackRepository
import com.example.ui.theme.StudioColors
import java.text.NumberFormat
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PaystackCheckoutDialog(
    checkoutState: PaystackCheckoutState,
    onVerifyNow: (String?) -> Unit,
    onReopenCheckout: () -> Unit,
    onDismiss: () -> Unit
) {
    if (checkoutState is PaystackCheckoutState.Idle) return

    val formatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Dialog(
        onDismissRequest = {
            if (checkoutState !is PaystackCheckoutState.Initializing &&
                checkoutState !is PaystackCheckoutState.Verifying
            ) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = checkoutState !is PaystackCheckoutState.Verifying,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioColors.Background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            color = StudioColors.Background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.Panel)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = StudioColors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.paystack_checkout_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioColors.TextPrimary
                            )
                            val subtitle = when (checkoutState) {
                                is PaystackCheckoutState.Initializing ->
                                    "${checkoutState.tier.displayName} · ${checkoutState.cycle.label}"
                                is PaystackCheckoutState.AwaitingCheckout ->
                                    "${checkoutState.tier.displayName} · ${checkoutState.cycle.label} · ₦${formatter.format(checkoutState.amountNgn)}"
                                is PaystackCheckoutState.Verifying ->
                                    "Verifying ${checkoutState.tier.displayName} (${checkoutState.reference})"
                                is PaystackCheckoutState.Failed ->
                                    "${checkoutState.tier.displayName} · ₦${formatter.format(checkoutState.amountNgn)}"
                                PaystackCheckoutState.Idle -> ""
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = checkoutState !is PaystackCheckoutState.Verifying,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_paystack_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Paystack checkout",
                            tint = StudioColors.TextSoft
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)

                when (checkoutState) {
                    is PaystackCheckoutState.Initializing -> {
                        CheckoutStatusBox(
                            title = "Preparing Paystack checkout…",
                            detail = "Connecting securely to Paystack for ${checkoutState.tier.displayName} (${checkoutState.cycle.label})."
                        )
                    }

                    is PaystackCheckoutState.Verifying -> {
                        CheckoutStatusBox(
                            title = "Verifying your payment…",
                            detail = "Confirming transaction ${checkoutState.reference} with Paystack before activating your plan."
                        )
                    }

                    is PaystackCheckoutState.AwaitingCheckout -> {
                        var isPageLoading by remember(checkoutState.authorizationUrl) { mutableStateOf(true) }
                        var loadedUrl by remember { mutableStateOf<String?>(null) }
                        var webViewRef by remember(checkoutState.reference) { mutableStateOf<WebView?>(null) }

                        DisposableEffect(checkoutState.reference) {
                            onDispose {
                                webViewRef?.let { wv ->
                                    wv.stopLoading()
                                    wv.clearHistory()
                                    wv.clearFormData()
                                    wv.clearCache(true)
                                    wv.destroy()
                                }
                                webViewRef = null
                            }
                        }

                        if (isPageLoading) {
                            LinearProgressIndicator(
                                color = StudioColors.Accent,
                                trackColor = StudioColors.ProgressTrack,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(Color.White)
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        webViewRef = this
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        @Suppress("DEPRECATION")
                                        settings.allowFileAccessFromFileURLs = false
                                        @Suppress("DEPRECATION")
                                        settings.allowUniversalAccessFromFileURLs = false
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        settings.setSupportMultipleWindows(false)
                                        settings.javaScriptCanOpenWindowsAutomatically = false
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            settings.safeBrowsingEnabled = true
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val url = request?.url?.toString().orEmpty()
                                                if (PaystackRepository.isCallbackRedirectUrl(url)) {
                                                    val ref = request?.url?.getQueryParameter("reference")
                                                        ?: request?.url?.getQueryParameter("trxref")
                                                    onVerifyNow(ref)
                                                    return true
                                                }
                                                return !request?.url?.scheme.equals("https", ignoreCase = true)
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                isPageLoading = false
                                            }
                                        }
                                    }
                                },
                                update = { webView ->
                                    webViewRef = webView
                                    if (loadedUrl != checkoutState.authorizationUrl &&
                                        PaystackRepository.isTrustedPaystackCheckoutUrl(checkoutState.authorizationUrl)
                                    ) {
                                        loadedUrl = checkoutState.authorizationUrl
                                        webView.loadUrl(checkoutState.authorizationUrl)
                                    }
                                }
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = StudioColors.BorderLine)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioColors.Panel)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StudioColors.BorderLine),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("paystack_cancel_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.cancel_processing),
                                    color = StudioColors.TextSoft
                                )
                            }

                            Button(
                                onClick = { onVerifyNow(null) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.Accent,
                                    contentColor = StudioColors.AccentOn
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("paystack_verify_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.paystack_verify_cta),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    is PaystackCheckoutState.Failed -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            StudioPanelCard {
                                Text(
                                    text = "Payment verification pending",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StudioColors.SkippedBg
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = checkoutState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioColors.TextSoft
                                )
                                if (checkoutState.reference != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Reference: ${checkoutState.reference}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioColors.TextMuted
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!checkoutState.authorizationUrl.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = onReopenCheckout,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, StudioColors.BorderLine),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Text("Back to Paystack", color = StudioColors.TextPrimary)
                                        }
                                    }
                                    Button(
                                        onClick = { onVerifyNow(checkoutState.reference) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.Accent,
                                            contentColor = StudioColors.AccentOn
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("paystack_retry_verify_button")
                                    ) {
                                        Text("Retry Verify", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }

                    PaystackCheckoutState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun CheckoutStatusBox(
    title: String,
    detail: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(color = StudioColors.Accent)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StudioColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = StudioColors.TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
