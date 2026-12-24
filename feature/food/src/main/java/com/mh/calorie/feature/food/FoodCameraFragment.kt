package com.mh.calorie.feature.food

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.mh.calorie.core.domain.repository.FoodRecognitionRepository
import com.mh.calorie.feature.food.databinding.FragmentFoodCameraBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.view.isVisible

@AndroidEntryPoint
class FoodCameraFragment : Fragment(R.layout.fragment_food_camera) {

    @Inject
    lateinit var recognitionRepo: FoodRecognitionRepository

    private var _binding: FragmentFoodCameraBinding? = null
    private val binding get() = _binding!!

    // 相机管理类，用来把相机生命周期和页面生命周期绑定
    private var cameraProvider: ProcessCameraProvider? = null
    /**
     * Preview      负责显示相机画面
     * ImageCapture 负责按下快门时保存照片
     */
    private var imageCapture: ImageCapture? = null
    private var flashMode = ImageCapture.FLASH_MODE_OFF

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if(granted) startCamera()
        else {
            toast(R.string.food_ai_permission_denied)
            findNavController().popBackStack()
        }
    }

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) recognizeUri(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFoodCameraBinding.bind(view)

        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnShutter.setOnClickListener { capturePhoto() }
        binding.btnGallery.setOnClickListener {
            pickImage.launch(
                PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    .build()
            )
        }
        binding.btnFlash.setOnClickListener { toggleFlash() }
        binding.modeIngredient.setOnClickListener { toast(R.string.food_ai_mode_coming_soon) }
        binding.modeOrder.setOnClickListener { toast(R.string.food_ai_mode_coming_soon) }
        binding.modeBarcode.setOnClickListener { toast(R.string.food_ai_mode_coming_soon) }
        binding.tvSample.setOnClickListener { toast(R.string.food_ai_mode_coming_soon) }

        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomPanel) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            v.updatePadding(bottom = bottom + resources.getDimensionPixelSize(com.mh.calorie.core.designsystem.R.dimen.space_16))
            insets
        }

        if(ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            requestPermission.launch(Manifest.permission.CAMERA)
        }

    }

    override fun onDestroyView() {
        super.onDestroyView()
        cameraProvider?.unbindAll()
        _binding = null
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(requireContext())
        /**
         * 第一个参数是初始化完成后执行的代码。
         * 第二个参数表示在主线程执行，因为操作 `PreviewView` 和相机 UI 必须在主线程。
         */
        future.addListener({
            if(_binding == null) return@addListener
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider) // 把相机画面连接到布局中的 `PreviewView`
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY) // 优先减少拍照延迟
                    .setFlashMode(flashMode)
                    .build()
                imageCapture = capture
                provider.unbindAll()
                provider.bindToLifecycle(
                    viewLifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture
                )
            } catch (_: Exception) {
                toast(R.string.food_ai_capture_failed)
            }
        }, ContextCompat.getMainExecutor(requireContext())
        )
    }

    private fun capturePhoto() {
        val capture = imageCapture ?: return
        val file = File(requireContext().cacheDir, "camera/food_${System.currentTimeMillis()}.jpg")
        file.parentFile?.mkdirs()
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        binding.btnShutter.isEnabled = false
        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {

                override fun onImageSaved(p0: ImageCapture.OutputFileResults) {
                    recognizeFile(file)
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e("FoodCamera", "capture failed", exception)
                    resetShutter()
                    toast(R.string.food_ai_capture_failed)
                }
            }
        )
    }

    private fun toggleFlash() {
        flashMode = if (flashMode == ImageCapture.FLASH_MODE_ON) {
            ImageCapture.FLASH_MODE_OFF
        } else {
            ImageCapture.FLASH_MODE_ON
        }
        imageCapture?.setFlashMode(flashMode)
        binding.btnFlash.alpha = if (flashMode == ImageCapture.FLASH_MODE_ON) 1f else 0.55f
    }

    private fun recognizeFile(file: File) {
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { file.readBytes() }.getOrNull()
            }
            if(bytes == null || bytes.isEmpty()) {
                resetShutter()
                toast(R.string.food_ai_image_read_failed)
                return@launch
            }
            recognizeBytes(bytes, "image/jpeg", file.name)
        }
    }

    private fun recognizeUri(uri: Uri) {
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val resolver = requireContext().contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if(bytes == null || bytes.isEmpty()) {
                resetShutter()
                toast(R.string.food_ai_image_read_failed)
                return@launch
            }
            recognizeBytes(bytes, mime, "food_${System.currentTimeMillis()}.jpg")
        }
    }

    private fun recognizeBytes(bytes: ByteArray, mediaType: String, fileName: String) {
        if (bytes.size > 10 * 1024 * 1024) {
            resetShutter()
            toast(R.string.food_ai_image_too_large)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val items = recognitionRepo.recognize(
                    imageBytes = bytes,
                    fileName = fileName,
                    mediaType = mediaType
                )
                if (items.isEmpty()) {
                    resetShutter()
                    toast(R.string.food_ai_no_result)
                    return@launch
                }
                val result = Bundle().apply {
                    putStringArrayList(ARG_NAMES, ArrayList(items.map { it.name }))
                    putFloatArray(ARG_CONFIDENCE, items.map { it.confidence }.toFloatArray())
                    putFloatArray(ARG_GRAMS, items.map { it.estimatedGrams }.toFloatArray())
                }
                parentFragmentManager.setFragmentResult(RESULT_KEY, result)
                findNavController().popBackStack()
            } catch (e: Exception) {
                Log.e("FoodCamera", "food recognition failed", e)
                resetShutter()
                toast(R.string.food_ai_recognize_failed)
            }
        }
    }

    private fun setLoading(show: Boolean) {
        if (_binding == null) return
        binding.loadingOverlay.isVisible = show
        binding.btnShutter.isEnabled = !show

        if (show) {
            cameraProvider?.unbindAll()
            binding.previewView.isVisible = false
        } else {
            binding.previewView.isVisible = true
            startCamera()
        }
    }

    private fun resetShutter() {
        setLoading(false)
    }

    private fun toast(res: Int) {
        Toast.makeText(requireContext(), res, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val RESULT_KEY = "food_ai_camera_result"
        const val ARG_NAMES = "names"
        const val ARG_CONFIDENCE = "confidence"
        const val ARG_GRAMS = "grams"
    }
}