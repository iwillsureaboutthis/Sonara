/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.screens.settings

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.util.AndroidRuntimeException
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.page_load_failed_with_error
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.sign_in_discord
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import org.jetbrains.compose.resources.stringResource

/**
 * Discord authorization inside Sonara: the authorize page loads in an
 * in-app WebView instead of leaving for a browser or the Discord app.
 * The custom-scheme redirect is intercepted here and handed to
 * [DiscordLoginFlow], so login never leaves the app.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscordAuthorizeScreen(
    session: DiscordAuthSession,
    onDismiss: () -> Unit,
    onCallback: (Uri) -> Unit,
) {
    BlockScreenshots()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var callbackHandled by remember { mutableStateOf(false) }
    val pageLoadFailed = stringResource(Res.string.page_load_failed_with_error, "")

    fun intercept(uri: Uri): Boolean {
        if ((uri.scheme == "sonara-auth" || uri.scheme == "metrolist-auth") && uri.host == "discord") {
            if (!callbackHandled) {
                callbackHandled = true
                onCallback(uri)
            }
            return true
        }
        // Keep authorization in-app: only https pages may load.
        return uri.scheme != "https"
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                removeAllViews()
                destroy()
            }
            webView = null
        }
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(Res.string.sign_in_discord)) },
                        navigationIcon = {
                            IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                                Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.cancel))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                },
            ) { paddingValues ->
                Box(Modifier.fillMaxSize().padding(paddingValues)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { webViewContext ->
                            val created =
                                try {
                                    WebView(webViewContext)
                                } catch (_: AndroidRuntimeException) {
                                    errorMessage = pageLoadFailed
                                    isLoading = false
                                    return@AndroidView View(webViewContext)
                                }
                            created.apply webView@{
                                webView = this
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(this@webView, true)
                                }
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    // Drop the WebView marker so Discord serves the normal login page.
                                    userAgentString = WebSettings.getDefaultUserAgent(webViewContext).replace("; wv", "")
                                }
                                webViewClient =
                                    object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView,
                                            request: WebResourceRequest,
                                        ): Boolean = request.isForMainFrame && intercept(request.url)

                                        override fun onPageStarted(
                                            view: WebView,
                                            url: String?,
                                            favicon: Bitmap?,
                                        ) {
                                            super.onPageStarted(view, url, favicon)
                                            val uri = url?.let(Uri::parse)
                                            if (uri != null && intercept(uri)) {
                                                view.stopLoading()
                                                return
                                            }
                                            isLoading = true
                                        }

                                        override fun onPageFinished(
                                            view: WebView,
                                            url: String?,
                                        ) {
                                            super.onPageFinished(view, url)
                                            isLoading = false
                                        }

                                        override fun onReceivedError(
                                            view: WebView,
                                            request: WebResourceRequest?,
                                            error: WebResourceError,
                                        ) {
                                            super.onReceivedError(view, request, error)
                                            if (request?.isForMainFrame != true) return
                                            // The redirect intercept above handles the callback;
                                            // a failed custom-scheme load is not a page error.
                                            if (request.url.scheme != "https") return
                                            isLoading = false
                                            errorMessage = pageLoadFailed + error.description
                                        }
                                    }
                                loadUrl(session.authorizeUrl)
                            }
                        },
                    )
                    if (isLoading && errorMessage == null) {
                        ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    errorMessage?.let { error ->
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    webView?.loadUrl(session.authorizeUrl)
                                },
                                modifier = Modifier.padding(top = 16.dp),
                            ) {
                                Text(stringResource(Res.string.retry))
                            }
                        }
                    }
                }
            }
        }
    }
}
