package com.zajfert.codescanner.presentation.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.http.SslError
import android.provider.Settings
import android.util.Log
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zajfert.codescanner.R
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.progress_indicator.LinearProgressIndicatorMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD

private sealed interface WebViewState {
    data object Loading : WebViewState
    data object Content : WebViewState
    data object NoInternet : WebViewState
    data object GenericError : WebViewState
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ScannerWebView(
    url: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var webViewState by remember(url) { mutableStateOf<WebViewState>(WebViewState.Loading) }
    var loadingProgress by remember(url) { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    BackHandler {
        val currentWebView = webView
        if (currentWebView?.canGoBack() == true) {
            currentWebView.goBack()
        } else {
            onClose()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBarMMD(
                title = {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_scanner),
                        )
                    }
                },
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { androidContext ->
                    WebView(androidContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        webViewClient = object : WebViewClient() {

                            var errorState: WebViewState? = null

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?,
                            ) {
                                Log.e(TAG, "Page started: $url, errorState=$errorState")
                                errorState = null
                                webViewState = WebViewState.Loading
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (webViewState == WebViewState.Loading) {
                                    webViewState = WebViewState.Content
                                }
                                Log.e(TAG, "Page finished: $url, errorState=$errorState")
                                errorState?.let {
                                    webViewState = it
                                    errorState = null
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    errorState = error?.errorCode?.toWebViewState()
                                        ?: WebViewState.GenericError
                                    Log.e(
                                        TAG,
                                        "Received error: ${error?.errorCode} ${error?.description}, url=${request.url}, errorState=$errorState",
                                    )
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    errorState = WebViewState.GenericError
                                    Log.e(
                                        TAG,
                                        "Received HTTP error: ${errorResponse?.statusCode} ${errorResponse?.reasonPhrase}, url=${request.url}, errorState=$errorState",
                                    )
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?,
                            ) {
                                handler?.cancel()
                                Log.e(
                                    TAG,
                                    "Received SSL error: ${error?.primaryError}, url=${error?.url}, errorState=$webViewState",
                                )
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadingProgress = (newProgress.coerceIn(0, 100) / 100f)
                                if (newProgress >= 100 && webViewState == WebViewState.Loading) {
                                    webViewState = WebViewState.Content
                                }
                            }
                        }
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        loadUrl(url)
                        webView = this
                    }
                },
                update = { view ->
                    webView = view
                    if (view.url != url) {
                        webViewState = WebViewState.Loading
                        loadingProgress = 0f
                        view.loadUrl(url)
                    }
                },
            )

            when (webViewState) {
                WebViewState.Content -> Unit
                WebViewState.Loading -> Unit
                WebViewState.NoInternet -> {
                    WebViewErrorCard(
                        title = stringResource(R.string.web_view_no_internet_title),
                        message = stringResource(R.string.web_view_no_internet_message),
                        primaryActionLabel = stringResource(R.string.open_network_settings),
                        onPrimaryAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        },
                        secondaryActionLabel = stringResource(R.string.web_view_retry),
                        onSecondaryAction = {
                            webViewState = WebViewState.Loading
                            webView?.reload()
                        },
                    )
                }

                WebViewState.GenericError -> {
                    WebViewErrorCard(
                        title = stringResource(R.string.web_view_generic_error_title),
                        message = stringResource(R.string.web_view_generic_error_message),
                        primaryActionLabel = stringResource(R.string.web_view_retry),
                        onPrimaryAction = {
                            webViewState = WebViewState.Loading
                            webView?.reload()
                        },
                    )
                }
            }


            if (webViewState == WebViewState.Loading) {
                LinearProgressIndicatorMMD(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    progress = { loadingProgress },
                    strokeCap = StrokeCap.Square,
                )
            }
        }
    }
}

@Composable
private fun WebViewErrorCard(
    title: String,
    message: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButtonMMD(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    onClick = onPrimaryAction,
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButtonMMD(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        onClick = onSecondaryAction,
                    ) {
                        Text(
                            text = secondaryActionLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

private fun Int.toWebViewState(): WebViewState {
    return when (this) {
        WebViewClient.ERROR_HOST_LOOKUP,
        WebViewClient.ERROR_CONNECT,
        WebViewClient.ERROR_TIMEOUT,
        WebViewClient.ERROR_IO,
        WebViewClient.ERROR_PROXY_AUTHENTICATION,
        WebViewClient.ERROR_UNSUPPORTED_AUTH_SCHEME,
        WebViewClient.ERROR_AUTHENTICATION -> WebViewState.NoInternet

        else -> WebViewState.GenericError
    }
}

private const val TAG = "ScannerWebView"

