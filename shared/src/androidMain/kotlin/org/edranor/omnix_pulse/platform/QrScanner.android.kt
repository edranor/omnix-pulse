/*
 * Copyright (C) 2026 Robert Scott
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.edranor.omnix_pulse.platform

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.Settings
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import org.edranor.omnix_pulse.theme.PulseNavy
import org.edranor.omnix_pulse.theme.pulseHeadingColor
import org.edranor.omnix_pulse.ui.PulseIcons
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

actual val isInAppQrScannerSupported: Boolean = true

@Composable
actual fun PlatformQrScannerDialog(
    onQrCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasRequestedPermission by remember { mutableStateOf(false) }
    var isPermanentlyDenied by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val currentOnQrCodeScanned by rememberUpdatedState(onQrCodeScanned)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        hasRequestedPermission = true
        val activity = context.findActivity()
        isPermanentlyDenied = isCameraPermissionPermanentlyDenied(
            hasPermission = granted,
            hasRequested = true,
            shouldShowRationale = activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) ?: true,
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                hasPermission = granted
                if (granted) {
                    isPermanentlyDenied = false
                } else if (hasRequestedPermission) {
                    val activity = context.findActivity()
                    isPermanentlyDenied = isCameraPermissionPermanentlyDenied(
                        hasPermission = false,
                        hasRequested = true,
                        shouldShowRationale = activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) ?: true,
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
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
                        Icon(PulseIcons.CameraAlt, contentDescription = null, tint = pulseHeadingColor(), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan BackOffice QR Code", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = pulseHeadingColor())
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
                            text = if (isPermanentlyDenied) {
                                "Camera access is disabled for Omnix Pulse. Enable Camera permission in App Settings to scan the BackOffice pairing QR code."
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
                                    if (isPermanentlyDenied) {
                                        val intent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null),
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                        }
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PulseNavy),
                            ) {
                                Text(
                                    if (isPermanentlyDenied) "Open App Settings" else "Grant Camera Access",
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                } else {
                    val holder = remember { CameraScannerHolder() }
                    val mainHandler = remember { Handler(Looper.getMainLooper()) }
                    val activeTextureView = remember { AtomicReference<TextureView?>(null) }

                    DisposableEffect(context, holder, mainHandler) {
                        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                        val displayListener = object : DisplayManager.DisplayListener {
                            override fun onDisplayAdded(displayId: Int) = Unit
                            override fun onDisplayRemoved(displayId: Int) = Unit
                            override fun onDisplayChanged(displayId: Int) {
                                val tv = activeTextureView.get() ?: return
                                if (tv.display?.displayId != displayId) return
                                val (previewSize, sensorOrientation) = synchronized(holder.lock) {
                                    if (holder.isDisposed) return
                                    holder.previewSize to holder.sensorOrientation
                                }
                                if (previewSize != null && tv.width > 0 && tv.height > 0) {
                                    applyPreviewTransform(
                                        textureView = tv,
                                        viewWidth = tv.width,
                                        viewHeight = tv.height,
                                        previewSize = previewSize,
                                        sensorOrientation = sensorOrientation,
                                    )
                                }
                            }
                        }
                        displayManager?.registerDisplayListener(displayListener, mainHandler)
                        onDispose {
                            displayManager?.unregisterDisplayListener(displayListener)
                            activeTextureView.set(null)
                            holder.dispose()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { viewContext ->
                                TextureView(viewContext).apply {
                                    val textureView = this
                                    activeTextureView.set(textureView)
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(
                                            surfaceTexture: SurfaceTexture,
                                            width: Int,
                                            height: Int,
                                        ) {
                                            holder.stopSession()
                                            val disposed = synchronized(holder.lock) { holder.isDisposed }
                                            if (!disposed) {
                                                cameraError = null
                                                startCameraQrScanner(
                                                    context = viewContext,
                                                    textureView = textureView,
                                                    surfaceTexture = surfaceTexture,
                                                    viewWidth = width,
                                                    viewHeight = height,
                                                    holder = holder,
                                                    mainHandler = mainHandler,
                                                    onQrCodeScanned = { decoded -> currentOnQrCodeScanned(decoded) },
                                                    onError = { cameraError = it },
                                                )
                                            }
                                        }

                                        override fun onSurfaceTextureSizeChanged(
                                            surfaceTexture: SurfaceTexture,
                                            width: Int,
                                            height: Int,
                                        ) {
                                            val (previewSize, sensorOrientation) = synchronized(holder.lock) {
                                                holder.previewSize to holder.sensorOrientation
                                            }
                                            if (previewSize != null) {
                                                applyPreviewTransform(
                                                    textureView = textureView,
                                                    viewWidth = width,
                                                    viewHeight = height,
                                                    previewSize = previewSize,
                                                    sensorOrientation = sensorOrientation,
                                                )
                                            }
                                        }

                                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                            holder.stopSession()
                                            return true
                                        }

                                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                                    }
                                }
                            },
                        )

                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .border(2.5.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(16.dp)),
                        )

                        if (cameraError != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.75f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = cameraError ?: "",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Point your camera at the QR code in BackOffice",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Cancel", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

internal class CameraScannerHolder {
    val lock = Any()
    var captureSession: CameraCaptureSession? = null
    var cameraDevice: CameraDevice? = null
    var imageReader: ImageReader? = null
    var previewSurface: Surface? = null
    var handlerThread: HandlerThread? = null
    var previewSize: Size? = null
    var sensorOrientation: Int = 90
    var isDisposed = false
    var sessionGeneration = 0

    fun isSessionActive(expectedGeneration: Int): Boolean = synchronized(lock) {
        !isDisposed && sessionGeneration == expectedGeneration
    }

    fun dispatchIfSessionActive(
        expectedGeneration: Int,
        action: () -> Unit,
    ): Boolean {
        if (!isSessionActive(expectedGeneration)) return false
        action()
        return true
    }

    fun stopSession(): Int = synchronized(lock) {
        stopSessionLocked()
    }

    fun stopSessionIfActive(expectedGeneration: Int): Int? = synchronized(lock) {
        if (isDisposed || sessionGeneration != expectedGeneration) return@synchronized null
        stopSessionLocked()
    }

    private fun stopSessionLocked(): Int {
        sessionGeneration++
        try {
            captureSession?.close()
        } catch (_: Exception) {
        }
        captureSession = null

        try {
            cameraDevice?.close()
        } catch (_: Exception) {
        }
        cameraDevice = null

        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            previewSurface?.release()
        } catch (_: Exception) {
        }
        previewSurface = null

        try {
            handlerThread?.quitSafely()
        } catch (_: Exception) {
        }
        handlerThread = null
        previewSize = null
        return sessionGeneration
    }

    fun dispose() {
        synchronized(lock) {
            isDisposed = true
            stopSessionLocked()
        }
    }
}

@SuppressLint("MissingPermission")
private fun startCameraQrScanner(
    context: Context,
    textureView: TextureView,
    surfaceTexture: SurfaceTexture,
    viewWidth: Int,
    viewHeight: Int,
    holder: CameraScannerHolder,
    mainHandler: Handler,
    onQrCodeScanned: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val sessionGen = synchronized(holder.lock) {
        if (holder.isDisposed) return
        holder.sessionGeneration
    }
    try {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
            facing == CameraCharacteristics.LENS_FACING_BACK
        } ?: manager.cameraIdList.firstOrNull()

        if (cameraId == null) {
            mainHandler.post {
                holder.dispatchIfSessionActive(sessionGen) {
                    onError("No camera available on this device.")
                }
            }
            return
        }

        val characteristics = manager.getCameraCharacteristics(cameraId)
        val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSize = chooseTargetSize(map?.getOutputSizes(SurfaceTexture::class.java))
        val analysisSize = chooseTargetSize(map?.getOutputSizes(ImageFormat.YUV_420_888))

        val thread = HandlerThread("OmnixPulseQrScanner").apply { start() }
        val backgroundHandler = Handler(thread.looper)

        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true,
                ),
            )
        }
        val hasDelivered = AtomicBoolean(false)
        var reusableYBuffer: ByteArray? = null

        val imageReader = ImageReader.newInstance(
            analysisSize.width,
            analysisSize.height,
            ImageFormat.YUV_420_888,
            2,
        )

        imageReader.setOnImageAvailableListener({ ir ->
            val image = try {
                ir.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener

            try {
                if (hasDelivered.get() || !holder.isSessionActive(sessionGen)) return@setOnImageAvailableListener
                val (decoded, bufferUsed) = decodeQrFromYuvImage(image, reader, reusableYBuffer)
                reusableYBuffer = bufferUsed
                if (!decoded.isNullOrBlank() && holder.isSessionActive(sessionGen) && hasDelivered.compareAndSet(false, true)) {
                    mainHandler.post {
                        holder.dispatchIfSessionActive(sessionGen) {
                            onQrCodeScanned(decoded)
                        }
                    }
                }
            } finally {
                reader.reset()
                image.close()
            }
        }, backgroundHandler)

        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(surfaceTexture)

        synchronized(holder.lock) {
            if (holder.isDisposed || holder.sessionGeneration != sessionGen) {
                imageReader.close()
                previewSurface.release()
                thread.quitSafely()
                return
            }
            holder.handlerThread = thread
            holder.imageReader = imageReader
            holder.previewSurface = previewSurface
            holder.previewSize = previewSize
            holder.sensorOrientation = sensorOrientation
        }

        mainHandler.post {
            holder.dispatchIfSessionActive(sessionGen) {
                applyPreviewTransform(
                    textureView = textureView,
                    viewWidth = textureView.width.takeIf { it > 0 } ?: viewWidth,
                    viewHeight = textureView.height.takeIf { it > 0 } ?: viewHeight,
                    previewSize = previewSize,
                    sensorOrientation = sensorOrientation,
                )
            }
        }

        fun postErrorIfActive(message: String) {
            if (!holder.isSessionActive(sessionGen)) return
            mainHandler.post {
                holder.dispatchIfSessionActive(sessionGen) {
                    onError(message)
                }
            }
        }

        val supportsContinuousFocus = characteristics
            .get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
            ?.contains(CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE) == true

        manager.openCamera(
            cameraId,
            object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    synchronized(holder.lock) {
                        if (holder.isDisposed || holder.sessionGeneration != sessionGen) {
                            camera.close()
                            return
                        }
                        holder.cameraDevice = camera
                    }
                    try {
                        val requestBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(previewSurface)
                            addTarget(imageReader.surface)
                            if (supportsContinuousFocus) {
                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            }
                        }

                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(previewSurface, imageReader.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    synchronized(holder.lock) {
                                        if (holder.isDisposed || holder.sessionGeneration != sessionGen) {
                                            session.close()
                                            return
                                        }
                                        holder.captureSession = session
                                    }
                                    try {
                                        session.setRepeatingRequest(requestBuilder.build(), null, backgroundHandler)
                                    } catch (e: Exception) {
                                        postErrorIfActive(e.message ?: "Camera preview failed.")
                                    }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    postErrorIfActive("Unable to configure camera session.")
                                }
                            },
                            backgroundHandler,
                        )
                    } catch (e: Exception) {
                        postErrorIfActive(e.message ?: "Unable to start camera preview.")
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    holder.stopSessionIfActive(sessionGen)
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    val stoppedGen = holder.stopSessionIfActive(sessionGen)
                    if (stoppedGen != null) {
                        mainHandler.post {
                            holder.dispatchIfSessionActive(stoppedGen) {
                                onError("Camera error ($error).")
                            }
                        }
                    }
                }
            },
            backgroundHandler,
        )
    } catch (e: Exception) {
        val stoppedGen = holder.stopSessionIfActive(sessionGen)
        if (stoppedGen != null) {
            mainHandler.post {
                holder.dispatchIfSessionActive(stoppedGen) {
                    onError(e.message ?: "Unable to open camera.")
                }
            }
        }
    }
}

internal fun isCameraPermissionPermanentlyDenied(
    hasPermission: Boolean,
    hasRequested: Boolean,
    shouldShowRationale: Boolean,
): Boolean = !hasPermission && hasRequested && !shouldShowRationale

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal data class PreviewTransformSpec(
    val scaleX: Float,
    val scaleY: Float,
    val rotationDegrees: Float,
)

internal fun computePreviewTransform(
    viewWidth: Int,
    viewHeight: Int,
    bufferWidth: Int,
    bufferHeight: Int,
    sensorOrientation: Int,
    displayRotation: Int,
): PreviewTransformSpec {
    if (viewWidth <= 0 || viewHeight <= 0 || bufferWidth <= 0 || bufferHeight <= 0) {
        return PreviewTransformSpec(scaleX = 1f, scaleY = 1f, rotationDegrees = 0f)
    }

    val normalizedSensor = ((sensorOrientation % 360) + 360) % 360
    val displayRotationDegrees = when (displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    val swapNaturalAxes = (normalizedSensor % 180) != 0
    val naturalWidth = if (swapNaturalAxes) bufferHeight.toFloat() else bufferWidth.toFloat()
    val naturalHeight = if (swapNaturalAxes) bufferWidth.toFloat() else bufferHeight.toFloat()

    val vw = viewWidth.toFloat()
    val vh = viewHeight.toFloat()
    val isQuarterTurn = (displayRotationDegrees % 180) != 0

    // Center-crop scale so the preview fills the TextureView without aspect distortion.
    val uniformScale = if (isQuarterTurn) {
        maxOf(vw / naturalHeight, vh / naturalWidth)
    } else {
        maxOf(vw / naturalWidth, vh / naturalHeight)
    }

    val scaleX = (naturalWidth * uniformScale) / vw
    val scaleY = (naturalHeight * uniformScale) / vh
    val rotationDegrees = ((360 - displayRotationDegrees) % 360).toFloat()

    return PreviewTransformSpec(
        scaleX = scaleX,
        scaleY = scaleY,
        rotationDegrees = rotationDegrees,
    )
}

private fun applyPreviewTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    previewSize: Size,
    sensorOrientation: Int,
) {
    val displayRotation = textureView.display?.rotation ?: Surface.ROTATION_0
    val spec = computePreviewTransform(
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        bufferWidth = previewSize.width,
        bufferHeight = previewSize.height,
        sensorOrientation = sensorOrientation,
        displayRotation = displayRotation,
    )
    val centerX = viewWidth / 2f
    val centerY = viewHeight / 2f
    val matrix = Matrix().apply {
        setScale(spec.scaleX, spec.scaleY, centerX, centerY)
        if (spec.rotationDegrees != 0f) {
            postRotate(spec.rotationDegrees, centerX, centerY)
        }
    }
    textureView.setTransform(matrix)
}

private fun chooseTargetSize(candidates: Array<Size>?): Size {
    if (candidates.isNullOrEmpty()) return Size(1280, 720)
    val underLimit = candidates.filter { it.width in 480..1280 && it.height in 360..1080 }
    val pool = underLimit.ifEmpty { candidates.toList() }
    return pool.minByOrNull { abs(it.width - 1280) + abs(it.height - 720) } ?: Size(1280, 720)
}

private fun decodeQrFromYuvImage(
    image: Image,
    reader: MultiFormatReader,
    reuseBuffer: ByteArray? = null,
): Pair<String?, ByteArray?> {
    val width = image.width
    val height = image.height
    if (width <= 0 || height <= 0 || image.planes.isEmpty()) return null to reuseBuffer

    val yPlane = image.planes[0]
    val yData = copyYPlaneLuminance(
        buffer = yPlane.buffer,
        width = width,
        height = height,
        rowStride = yPlane.rowStride,
        pixelStride = yPlane.pixelStride,
        reuseBuffer = reuseBuffer,
    )
    val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)

    try {
        val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
        if (!result.text.isNullOrBlank()) return result.text to yData
    } catch (_: ReaderException) {
    } finally {
        reader.reset()
    }

    val inverted = try {
        val invertedResult = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert())))
        invertedResult.text?.takeIf { it.isNotBlank() }
    } catch (_: ReaderException) {
        null
    } finally {
        reader.reset()
    }
    return inverted to yData
}

internal fun copyYPlaneLuminance(
    buffer: ByteBuffer,
    width: Int,
    height: Int,
    rowStride: Int,
    pixelStride: Int,
    reuseBuffer: ByteArray? = null,
): ByteArray {
    buffer.rewind()
    val requiredSize = width * height
    val data = if (reuseBuffer != null && reuseBuffer.size == requiredSize) reuseBuffer else ByteArray(requiredSize)

    if (pixelStride == 1 && rowStride == width) {
        buffer.get(data, 0, minOf(data.size, buffer.remaining()))
        return data
    }

    for (row in 0 until height) {
        val rowStart = row * rowStride
        if (rowStart >= buffer.limit()) break
        if (pixelStride == 1) {
            buffer.position(rowStart)
            val copyCount = minOf(width, buffer.remaining())
            buffer.get(data, row * width, copyCount)
        } else {
            for (col in 0 until width) {
                val idx = rowStart + col * pixelStride
                if (idx < buffer.limit()) {
                    data[row * width + col] = buffer.get(idx)
                }
            }
        }
    }
    return data
}
