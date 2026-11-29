/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package org.edranor.omnix_pulse.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.concurrent.Volatile
import kotlinx.cinterop.readValue
import org.edranor.omnix_pulse.theme.PulseNavy
import org.edranor.omnix_pulse.theme.pulseHeadingColor
import org.edranor.omnix_pulse.ui.PulseIcons
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVAuthorizationStatusRestricted
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

actual val isInAppQrScannerSupported: Boolean = true

@Composable
actual fun PlatformQrScannerDialog(
    onQrCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var authStatus by remember {
        mutableStateOf(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo))
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val currentOnQrCodeScanned by rememberUpdatedState(onQrCodeScanned)

    val hasPermission = authStatus == AVAuthorizationStatusAuthorized
    val isDenied = authStatus == AVAuthorizationStatusDenied || authStatus == AVAuthorizationStatusRestricted

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                authStatus = AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        if (authStatus == AVAuthorizationStatusNotDetermined) {
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                dispatch_async(dispatch_get_main_queue()) {
                    authStatus = if (granted) {
                        AVAuthorizationStatusAuthorized
                    } else {
                        AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            PulseIcons.CameraAlt,
                            contentDescription = null,
                            tint = pulseHeadingColor(),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Scan BackOffice QR Code",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = pulseHeadingColor(),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(PulseIcons.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasPermission) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (isDenied) {
                                "Camera access is disabled for Omnix Pulse. Enable Camera permission in Settings to scan the BackOffice pairing QR code."
                            } else {
                                "Camera access is needed to scan the BackOffice pairing QR code."
                            },
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onDismiss) {
                                Text("Cancel", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    if (isDenied) {
                                        val settingsUrl = NSURL.URLWithString(UIApplicationOpenSettingsURLString)
                                        if (settingsUrl != null) {
                                            UIApplication.sharedApplication.openURL(
                                                settingsUrl,
                                                options = emptyMap<Any?, Any>(),
                                                completionHandler = null,
                                            )
                                        }
                                    } else {
                                        AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                                            dispatch_async(dispatch_get_main_queue()) {
                                                authStatus = if (granted) {
                                                    AVAuthorizationStatusAuthorized
                                                } else {
                                                    AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)
                                                }
                                            }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PulseNavy),
                            ) {
                                Text(
                                    if (isDenied) "Open Settings" else "Grant Camera Access",
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        UIKitView(
                            factory = {
                                IosQrPreviewView(
                                    onScanned = { code -> currentOnQrCodeScanned(code) },
                                    onError = { err -> cameraError = err },
                                ).apply {
                                    startScanning()
                                }
                            },
                            onRelease = { view ->
                                view.stopScanning()
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Viewfinder overlay frame
                        Box(
                            modifier = Modifier
                                .size(200.dp)
                                .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp)),
                        )

                        cameraError?.let { err ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.78f))
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = err,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Point your camera at the QR code in BackOffice -> Settings -> Pair Omnix Pulse App.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private class IosQrPreviewView(
    private val onScanned: (String) -> Unit,
    private val onError: (String) -> Unit,
) : UIView(frame = CGRectZero.readValue()) {

    private val sessionQueue = dispatch_queue_create("org.edranor.omnix_pulse.qr_session", null)
    private var captureSession: AVCaptureSession? = null
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var metadataDelegate: QrMetadataDelegate? = null
    private var hasDelivered = false
    @Volatile
    private var isStopped = false

    init {
        backgroundColor = UIColor.blackColor
    }

    fun startScanning() {
        if (captureSession != null) return
        isStopped = false

        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
        if (device == null) {
            onError("No camera available on this device.")
            return
        }

        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, error = null)
        if (input == null) {
            onError("Unable to access the device camera.")
            return
        }

        val session = AVCaptureSession()
        if (!session.canAddInput(input)) {
            onError("Unable to configure camera input for QR scanning.")
            return
        }
        session.addInput(input)

        val output = AVCaptureMetadataOutput()
        if (!session.canAddOutput(output)) {
            onError("Unable to configure QR code metadata output.")
            return
        }
        session.addOutput(output)

        if (!output.availableMetadataObjectTypes.contains(AVMetadataObjectTypeQRCode)) {
            onError("QR code scanning is not supported on this device.")
            return
        }

        val delegate = QrMetadataDelegate { value ->
            if (!hasDelivered) {
                hasDelivered = true
                stopScanning()
                onScanned(value)
            }
        }
        output.setMetadataObjectsDelegate(delegate, queue = dispatch_get_main_queue())
        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)

        val preview = AVCaptureVideoPreviewLayer.layerWithSession(session)
        preview.videoGravity = AVLayerVideoGravityResizeAspectFill
        preview.frame = bounds
        layer.addSublayer(preview)

        metadataDelegate = delegate
        previewLayer = preview
        captureSession = session

        dispatch_async(sessionQueue) {
            if (!isStopped && !session.running) {
                session.startRunning()
            }
        }
    }

    fun stopScanning() {
        isStopped = true
        val session = captureSession ?: return
        captureSession = null
        metadataDelegate = null
        previewLayer?.removeFromSuperlayer()
        previewLayer = null
        dispatch_async(sessionQueue) {
            if (session.running) {
                session.stopRunning()
            }
        }
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        previewLayer?.frame = bounds
    }
}

private class QrMetadataDelegate(
    private val onQrValue: (String) -> Unit,
) : NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection,
    ) {
        val qrObject = didOutputMetadataObjects
            .filterIsInstance<AVMetadataMachineReadableCodeObject>()
            .firstOrNull { !it.stringValue.isNullOrBlank() }
        val value = qrObject?.stringValue ?: return
        onQrValue(value)
    }
}
