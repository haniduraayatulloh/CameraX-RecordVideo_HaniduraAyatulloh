package com.example.praktikumbab9_haniduraayatulloh

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CameraAppScreen()
            }
        }
    }
}

@Composable
fun CameraAppScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { ContextCompat.getMainExecutor(context) }

    var isCameraPermissionGranted by remember { mutableStateOf(false) }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var videoCapture: VideoCapture<Recorder>? by remember { mutableStateOf(null) }
    var previewView: PreviewView? by remember { mutableStateOf(null) }
    var lastMediaUri: Uri? by remember { mutableStateOf(null) }

    var currentSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var currentCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var isTorchActive by remember { mutableStateOf(false) }

    var currentRecording: Recording? by remember { mutableStateOf(null) }
    var isRecording by remember { mutableStateOf(false) }

    val permissionsToRequest = remember {
        val requiredPermissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            requiredPermissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        requiredPermissions.toTypedArray()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        isCameraPermissionGranted = grants[Manifest.permission.CAMERA] ?: false
        if (!isCameraPermissionGranted) {
            Log.w("KameraKu", "Izin kamera ditolak.")
        }
    }

    LaunchedEffect(Unit) {
        launcher.launch(permissionsToRequest)
    }

    if (isCameraPermissionGranted) {
        Box(modifier = Modifier.fillMaxSize()) {

            CameraPreview { view ->
                previewView = view
            }

            LaunchedEffect(previewView, lifecycleOwner, currentSelector) {
                previewView?.let { view ->
                    try {
                        val provider = getCameraProvider(context)
                        provider.unbindAll()

                        val preview = createPreview(view)
                        val vc = createVideoCapture(context)
                        val ic = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()

                        currentCamera = provider.bindToLifecycle(
                            lifecycleOwner,
                            currentSelector,
                            preview,
                            ic,
                            vc
                        )

                        imageCapture = ic
                        videoCapture = vc

                        ic.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
                        currentCamera?.cameraControl?.enableTorch(isTorchActive)

                    } catch (e: Exception) {
                        Log.e("KameraKu", "Binding gagal: ${e.message}", e)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            isTorchActive = !isTorchActive
                            currentCamera?.cameraControl?.enableTorch(isTorchActive)
                        },
                        enabled = currentCamera?.cameraInfo?.hasFlashUnit() == true
                    ) {
                        Text(if (isTorchActive) "Torch ON" else "Torch OFF")
                    }

                    Button(onClick = {
                        currentSelector = if (currentSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        isTorchActive = false
                    }) {
                        Text("Switch Camera")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            imageCapture?.let { ic ->
                                takePhoto(context, ic) { uri ->
                                    lastMediaUri = uri
                                }
                            }
                        },
                        enabled = !isRecording
                    ) {
                        Text("Ambil Foto")
                    }

                    Button(
                        onClick = {
                            if (isRecording) {
                                currentRecording?.stop()
                            } else {
                                videoCapture?.let { vc ->
                                    currentRecording = startRecording(
                                        context = context,
                                        videoCapture = vc,
                                        executor = executor,
                                        onStarted = { isRecording = true },
                                        onStopped = { uri ->
                                            isRecording = false
                                            lastMediaUri = uri
                                            if (uri != null) {
                                                Log.d("KameraKu", "Video berhasil disimpan: $uri")
                                            }
                                        }
                                    )
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(if (isRecording) "Hentikan" else "Rekam")
                    }
                }
            }

            lastMediaUri?.let {
                Text("Media tersimpan di Galeri!",
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Akses Kamera dan Audio diperlukan untuk melanjutkan.")
        }
    }
}

@Composable
fun CameraPreview(onPreviewReady: (PreviewView) -> Unit) {
    AndroidView(
        factory = { context ->
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                post { onPreviewReady(this) }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

suspend fun getCameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({ cont.resume(future.get()) {} },
            ContextCompat.getMainExecutor(context))
    }

fun createPreview(view: PreviewView): Preview {
    return Preview.Builder().build().also {
        it.setSurfaceProvider(view.surfaceProvider)
    }
}

fun createVideoCapture(context: Context): VideoCapture<Recorder> {
    val qualitySelector = QualitySelector.from(Quality.HIGHEST)
    val recorder = Recorder.Builder()
        .setQualitySelector(qualitySelector)
        .build()

    return VideoCapture.withOutput(recorder)
}

fun takePhoto(ctx: Context, ic: ImageCapture, onSaved: (Uri) -> Unit) {
    val name = "IMG_${System.currentTimeMillis()}.jpg"

    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.P) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Kameraku")
        }
    }

    val outputOptions = ImageCapture.OutputFileOptions
        .Builder(
            ctx.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        )
        .build()

    ic.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(ctx),
        object : ImageCapture.OnImageSavedCallback {
            override fun onError(exc: ImageCaptureException) {
                Log.e("KameraKu", "Gagal menyimpan foto: ${exc.message}", exc)
                Toast.makeText(ctx, "Gagal menyimpan foto: ${exc.message}", Toast.LENGTH_LONG).show()
            }

            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                Log.d("KameraKu", "Foto berhasil disimpan: ${output.savedUri}")
                Toast.makeText(ctx, "Foto berhasil disimpan!", Toast.LENGTH_SHORT).show()
                output.savedUri?.let(onSaved)
            }
        }
    )
}

fun startRecording(
    context: Context,
    videoCapture: VideoCapture<Recorder>,
    executor: java.util.concurrent.Executor,
    onStarted: () -> Unit,
    onStopped: (Uri?) -> Unit
): Recording {
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_${System.currentTimeMillis()}")
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Kameraku")
    }

    val mediaStoreOutput = MediaStoreOutputOptions.Builder(
        context.contentResolver,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    ).setContentValues(contentValues).build()

    val pendingRecording = videoCapture.output.prepareRecording(context, mediaStoreOutput)

    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
        pendingRecording.withAudioEnabled()
    }

    return pendingRecording.start(executor) { recordEvent ->
        when (recordEvent) {
            is VideoRecordEvent.Start -> onStarted()
            is VideoRecordEvent.Finalize -> {
                onStopped(recordEvent.outputResults.outputUri)
                if (recordEvent.hasError()) {
                    Log.e("KameraKu", "Gagal menyimpan video: ${recordEvent.error}", recordEvent.cause)
                }
            }
        }
    }
}
