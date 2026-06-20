package com.zajfert.codescanner.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zajfert.codescanner.R
import com.zajfert.codescanner.presentation.components.ScanDetailsScreen
import com.zajfert.codescanner.presentation.components.ScannerCameraPreview
import com.zajfert.codescanner.presentation.components.ScannerWebView
import com.zajfert.codescanner.presentation.model.ScannerDestination
import com.zajfert.codescanner.presentation.model.ScannerUiState
import com.zajfert.codescanner.presentation.viewmodel.ScannerViewModel
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD

@Composable
fun CodeScannerApp(
    viewModel: ScannerViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState = viewModel.uiState
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCameraPermissionChanged by rememberUpdatedState(viewModel::onCameraPermissionChanged)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = viewModel::onCameraPermissionChanged,
    )

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentOnCameraPermissionChanged(context.hasCameraPermission())
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onCameraPermissionChanged(context.hasCameraPermission())
    }

    LaunchedEffect(uiState.hasCameraPermission, uiState.hasRequestedCameraPermission) {
        if (uiState.hasCameraPermission == false && !uiState.hasRequestedCameraPermission) {
            viewModel.onPermissionRequestLaunched()
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    when (uiState.destination) {
        ScannerDestination.WEB_VIEW -> {
            val webUrl = uiState.lastScannedCode?.webViewUrl
            if (webUrl != null) {
                ScannerWebView(
                    url = webUrl,
                    onClose = viewModel::onCloseWebView,
                    modifier = modifier.fillMaxSize(),
                )
            } else {
                viewModel.onCloseWebView()
            }
        }

        ScannerDestination.DETAILS -> {
            val scannedCode = uiState.lastScannedCode
            if (scannedCode != null) {
                ScanDetailsScreen(
                    scannedCode = scannedCode,
                    onBack = viewModel::onBackFromDetails,
                    onOpenWebView = viewModel::onOpenWebView,
                    modifier = modifier,
                )
            } else {
                viewModel.onResumeScanning()
            }
        }

        ScannerDestination.HOME -> {
            ScannerHomeScreen(
                uiState = uiState,
                modifier = modifier,
                onRequestPermission = {
                    viewModel.onPermissionRequestLaunched()
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onTorchToggle = viewModel::onTorchToggle,
                onTorchAvailabilityChanged = viewModel::onTorchAvailabilityChanged,
                onCodeScanned = viewModel::onCodeScanned,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScannerHomeScreen(
    uiState: ScannerUiState,
    onRequestPermission: () -> Unit,
    onTorchToggle: () -> Unit,
    onTorchAvailabilityChanged: (Boolean) -> Unit,
    onCodeScanned: (rawValue: String, formatDisplayName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBarMMD(
                title = { Text(text = stringResource(R.string.scanner_title)) },
                actions = {
                    if (uiState.hasCameraPermission == true && uiState.isTorchAvailable) {
                        IconButton(
                            modifier = Modifier.padding(end = 8.dp),
                            onClick = onTorchToggle,
                        ) {
                            Icon(
                                imageVector = if (uiState.isTorchEnabled) {
                                    Icons.Outlined.FlashlightOff
                                } else {
                                    Icons.Outlined.FlashlightOn
                                },
                                contentDescription = if (uiState.isTorchEnabled) {
                                    stringResource(R.string.torch_off)
                                } else {
                                    stringResource(R.string.torch_on)
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        CameraSection(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            uiState = uiState,
            onRequestPermission = onRequestPermission,
            onTorchAvailabilityChanged = onTorchAvailabilityChanged,
            onCodeScanned = onCodeScanned,
        )
    }
}

@Composable
private fun CameraSection(
    uiState: ScannerUiState,
    onRequestPermission: () -> Unit,
    onTorchAvailabilityChanged: (Boolean) -> Unit,
    onCodeScanned: (rawValue: String, formatDisplayName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (uiState.hasCameraPermission == true) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
            ) {
                ScannerCameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    isScanning = uiState.isScanning,
                    isTorchEnabled = uiState.isTorchEnabled,
                    onTorchAvailabilityChanged = onTorchAvailabilityChanged,
                    onCodeScanned = onCodeScanned,
                )
                ScannerGuideOverlay()
            }
        } else {
            PermissionSection(
                permissionLoaded = uiState.hasCameraPermission != null,
                modifier = Modifier
                    .fillMaxSize()
                    .background(color = MaterialTheme.colorScheme.onSurface)
                    .weight(1f),
                onRequestPermission = onRequestPermission,
            )
        }
    }
}

@Composable
private fun ScannerGuideOverlay(
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val scanFrameSize = (maxWidth * 0.7f)
            .coerceAtMost(maxHeight * 0.7f)
            .coerceAtMost(280.dp)
        val horizontalMaskWidth = ((maxWidth - scanFrameSize) / 2f)
            .coerceAtLeast(0.dp)
        val verticalMaskHeight = ((maxHeight - scanFrameSize) / 2f)
            .coerceAtLeast(0.dp)
        val maskColor = Color.Black.copy(alpha = 0.35f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(verticalMaskHeight)
                .align(Alignment.TopCenter)
                .background(maskColor),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(verticalMaskHeight)
                .align(Alignment.BottomCenter)
                .background(maskColor),
        )

        Box(
            modifier = Modifier
                .width(horizontalMaskWidth)
                .height(scanFrameSize)
                .align(Alignment.CenterStart)
                .background(maskColor),
        )

        Box(
            modifier = Modifier
                .width(horizontalMaskWidth)
                .height(scanFrameSize)
                .align(Alignment.CenterEnd)
                .background(maskColor),
        )

        Box(
            modifier = Modifier
                .size(scanFrameSize),
        ) {
            CornerMarker(modifier = Modifier.align(Alignment.TopStart))
            CornerMarker(
                modifier = Modifier.align(Alignment.TopEnd),
                mirrorHorizontally = true,
            )
            CornerMarker(
                modifier = Modifier.align(Alignment.BottomStart),
                mirrorVertically = true,
            )
            CornerMarker(
                modifier = Modifier.align(Alignment.BottomEnd),
                mirrorHorizontally = true,
                mirrorVertically = true,
            )
        }
    }
}

@Composable
private fun CornerMarker(
    modifier: Modifier = Modifier,
    mirrorHorizontally: Boolean = false,
    mirrorVertically: Boolean = false,
) {
    val cornerAlignment = when {
        mirrorHorizontally && mirrorVertically -> Alignment.BottomEnd
        mirrorHorizontally -> Alignment.TopEnd
        mirrorVertically -> Alignment.BottomStart
        else -> Alignment.TopStart
    }

    Box(
        modifier = modifier.size(40.dp),
    ) {
        Box(
            modifier = Modifier
                .align(cornerAlignment)
                .width(28.dp)
                .height(4.dp)
                .background(MaterialTheme.colorScheme.surface),
        )
        Box(
            modifier = Modifier
                .align(cornerAlignment)
                .width(4.dp)
                .height(28.dp)
                .background(MaterialTheme.colorScheme.surface),
        )
    }
}

@Composable
private fun PermissionSection(
    permissionLoaded: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (!permissionLoaded) { return@Box }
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
                    text = stringResource(R.string.permission_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.permission_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButtonMMD(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    onClick = onRequestPermission,
                ) {
                    Text(
                        text = stringResource(R.string.grant_permission),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private fun android.content.Context.hasCameraPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
}

