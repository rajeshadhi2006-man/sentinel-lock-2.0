package com.sentinel.intruderguard.platform.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.sentinel.intruderguard.data.security.EvidenceFileStore
import com.sentinel.intruderguard.domain.model.CaptureStatus
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class FrontCaptureResult(
    val captureStatus: CaptureStatus,
    val photoFilePath: String?,
    val detail: String,
    val isEncrypted: Boolean
)

class FrontCameraCaptureEngine(
    private val context: Context,
    private val evidenceFileStore: EvidenceFileStore
) {
    suspend fun captureEncryptedFrontPhoto(
        lifecycleOwner: LifecycleOwner,
        incidentId: String
    ): FrontCaptureResult {
        return try {
            val provider = getCameraProvider()
            val hasFront = withContext(Dispatchers.Main) {
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            }
            if (!hasFront) {
                return FrontCaptureResult(
                    captureStatus = CaptureStatus.NO_FRONT_CAMERA,
                    photoFilePath = null,
                    detail = "CameraX reports no available DEFAULT_FRONT_CAMERA on this device.",
                    isEncrypted = false
                )
            }

            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                .build()

            Log.i("FrontCameraCapture", "Binding CameraX front camera for $incidentId")
            withContext(Dispatchers.Main) {
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    imageCapture
                )
            }

            // Brief warm-up so Camera2 session finishes configuring before takePicture
            delay(250)
            val jpegBytes = captureJpegBytes(imageCapture)
            Log.i("FrontCameraCapture", "Captured ${jpegBytes.size} bytes for $incidentId")

            withContext(Dispatchers.Main) {
                provider.unbindAll()
            }

            val encryptedPath = evidenceFileStore.saveEncryptedPhoto(incidentId, jpegBytes)
            FrontCaptureResult(
                captureStatus = CaptureStatus.CAPTURED_ENCRYPTED,
                photoFilePath = encryptedPath,
                detail = "Captured ${jpegBytes.size} bytes from front camera and encrypted with AES-256-GCM (Android Keystore).",
                isEncrypted = true
            )
        } catch (se: SecurityException) {
            Log.w("FrontCameraCapture", "SecurityException for $incidentId", se)
            FrontCaptureResult(
                captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
                photoFilePath = null,
                detail = "SecurityException while accessing camera: ${se.message ?: "blocked by Android policy"}",
                isEncrypted = false
            )
        } catch (t: Throwable) {
            Log.e("FrontCameraCapture", "CameraX capture failed for $incidentId", t)
            FrontCaptureResult(
                captureStatus = CaptureStatus.CAPTURE_FAILED,
                photoFilePath = null,
                detail = "CameraX capture error: ${t.javaClass.simpleName}: ${t.message ?: "unknown error"}",
                isEncrypted = false
            )
        }
    }

    private suspend fun getCameraProvider(): ProcessCameraProvider =
        suspendCancellableCoroutine { cont ->
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                {
                    try {
                        cont.resume(future.get())
                    } catch (t: Throwable) {
                        cont.resumeWithException(t)
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }

    private suspend fun captureJpegBytes(imageCapture: ImageCapture): ByteArray =
        suspendCancellableCoroutine { cont ->
            imageCapture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        try {
                            val bytes = imageProxyToByteArray(image)
                            image.close()
                            cont.resume(bytes)
                        } catch (t: Throwable) {
                            image.close()
                            cont.resumeWithException(t)
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        cont.resumeWithException(exception)
                    }
                }
            )
        }

    private fun imageProxyToByteArray(image: ImageProxy): ByteArray {
        val buffer: ByteBuffer = image.planes[0].buffer
        buffer.rewind()
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return bytes
    }
}
