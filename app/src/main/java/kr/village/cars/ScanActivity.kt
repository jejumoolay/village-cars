package kr.village.cars

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import java.util.Locale
import java.util.concurrent.Executors

/** 실시간 카메라로 번호판을 읽어 누구 차인지 알려 주는 화면 */
class ScanActivity : AppCompatActivity() {
    private val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    private val exec = Executors.newSingleThreadExecutor()
    private var cars: List<Car> = emptyList()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    // 같은 번호판을 연속 2번 읽어야 결과를 보여 줍니다 (잘못 읽는 것 방지).
    private var candidate = ""
    private var streak = 0
    private var shownKey = ""
    private var lastSpokenKey = ""
    private var lastSpokenAt = 0L
    private var unknownPlate = ""
    private var shownCar: Car? = null
    private var photoIdx = 0

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startCamera() else {
            Toast.makeText(this, "카메라를 허용해야 쓸 수 있어요", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan)
        fitSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.KOREAN
                ttsReady = true
            }
        }
        findViewById<MaterialButton>(R.id.btnClose).setOnClickListener { finish() }
        // 결과 사진을 누르면 앞·뒤·옆 사진을 차례로 보여 줍니다.
        findViewById<ImageView>(R.id.resImg).setOnClickListener {
            val c = shownCar ?: return@setOnClickListener
            if (c.photos.size < 2) return@setOnClickListener
            photoIdx = (photoIdx + 1) % c.photos.size
            CarStore.loadPhoto(this, c.photos[photoIdx].file)?.let { findViewById<ImageView>(R.id.resImg).setImageBitmap(it) }
        }
        findViewById<MaterialButton>(R.id.btnRegister).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java).putExtra("plate", pretty(unknownPlate)))
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else askCamera.launch(Manifest.permission.CAMERA)
    }

    override fun onResume() {
        super.onResume()
        cars = CarStore.load(this)
        shownKey = ""
        if (cars.isEmpty()) setResult("등록된 차가 없어요", "먼저 차량을 등록해 주세요", null, false)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = findViewById<PreviewView>(R.id.preview).surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(exec) { analyze(it) }
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        val media = proxy.image ?: run { proxy.close(); return }
        val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
        recognizer.process(img)
            .addOnSuccessListener { onText(it.text) }
            .addOnCompleteListener { proxy.close() }
    }

    private fun onText(text: String) {
        val plates = Plate.find(text)
        if (plates.isEmpty()) { streak = 0; return }
        // 등록된 차와 맞는 번호판을 우선으로 봅니다.
        val hit = plates.firstNotNullOfOrNull { p -> Plate.match(p, cars)?.let { p to it } }
        val key = hit?.second?.id ?: plates.first()
        if (key == candidate) streak++ else { candidate = key; streak = 1 }
        val need = if (hit != null) 2 else 3
        if (streak < need || key == shownKey) return
        shownKey = key

        if (hit != null) {
            val car = hit.second
            val line = "앞차는 ${car.name} 차야"
            setResult(line, "${car.plate}  ${car.desc}".trim(), car, false)
            speak(car.id, line)
        } else {
            unknownPlate = plates.first()
            setResult("마을 차가 아니에요", "읽은 번호: ${pretty(unknownPlate)}", null, true)
            speak(unknownPlate, "등록 안 된 차예요")
        }
    }

    private fun pretty(p: String): String {
        val m = Regex("(\\d{2,3}[가-힣])(\\d{4})").find(p) ?: return p
        return "${m.groupValues[1]} ${m.groupValues[2]}"
    }

    private fun speak(key: String, line: String) {
        val now = SystemClock.elapsedRealtime()
        if (key == lastSpokenKey && now - lastSpokenAt < 8000) return
        lastSpokenKey = key; lastSpokenAt = now
        if (ttsReady) tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, key)
    }

    private fun setResult(title: String, sub: String, car: Car?, unknown: Boolean) {
        findViewById<TextView>(R.id.resTitle).text = title
        findViewById<TextView>(R.id.resSub).text = sub
        findViewById<LinearLayout>(R.id.panel).setBackgroundColor(
            ContextCompat.getColor(this, if (unknown) R.color.sub else R.color.green))
        val iv = findViewById<ImageView>(R.id.resImg)
        shownCar = car; photoIdx = 0
        val bmp = car?.let { CarStore.cover(this, it) }
        if (bmp != null) { iv.setImageBitmap(bmp); iv.visibility = View.VISIBLE } else iv.visibility = View.GONE
        findViewById<View>(R.id.btnRegister).visibility = if (unknown) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        tts?.shutdown()
        recognizer.close()
        exec.shutdown()
    }
}
