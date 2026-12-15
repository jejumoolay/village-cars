package kr.village.cars

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.util.UUID

class EditActivity : AppCompatActivity() {
    /** 화면에서 고치는 중인 사진: 이미 저장된 파일(file) 또는 새로 찍은 사진(bmp) */
    private class Item(var file: String?, val bmp: Bitmap, var label: String)

    private var editing: Car? = null
    private lateinit var carId: String
    private val items = mutableListOf<Item>()
    private var shotUri: Uri? = null

    private val shoot = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = shotUri
        if (ok && u != null) decode(u)?.let { add(it, askLabel = true) }
    }
    private val pick = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val bmps = uris.mapNotNull { decode(it) }
        if (bmps.size == 1) add(bmps[0], askLabel = true)
        else bmps.forEach { add(it, askLabel = false) }
    }

    private fun field(id: Int) = findViewById<TextInputEditText>(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)
        fitSystemBars()

        val id = intent.getStringExtra("id")
        editing = id?.let { i -> CarStore.load(this).firstOrNull { it.id == i } }
        carId = editing?.id ?: UUID.randomUUID().toString()
        editing?.let { c ->
            findViewById<TextView>(R.id.title).text = "차량 정보 고치기"
            field(R.id.name).setText(c.name)
            field(R.id.plate).setText(c.plate)
            field(R.id.model).setText(c.model)
            field(R.id.color).setText(c.color)
            field(R.id.note).setText(c.note)
            c.photos.forEach { p -> CarStore.loadPhoto(this, p.file)?.let { items += Item(p.file, it, p.label) } }
            findViewById<View>(R.id.btnDelete).visibility = View.VISIBLE
        }
        intent.getStringExtra("plate")?.let { field(R.id.plate).setText(it) }
        renderPhotos()

        findViewById<MaterialButton>(R.id.btnShoot).setOnClickListener {
            val dir = File(cacheDir, "shots").apply { mkdirs() }
            val f = File(dir, "shot.jpg")
            shotUri = FileProvider.getUriForFile(this, "$packageName.files", f)
            shoot.launch(shotUri!!)
        }
        findViewById<MaterialButton>(R.id.btnGallery).setOnClickListener { pick.launch("image/*") }
        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { save() }
        findViewById<MaterialButton>(R.id.btnDelete).setOnClickListener {
            val c = editing ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setMessage("${c.name} 차량을 삭제할까요?")
                .setPositiveButton("삭제") { _, _ -> CarStore.delete(this, c.id); finish() }
                .setNegativeButton("취소", null).show()
        }
    }

    /** 아직 없는 방향을 먼저 추천합니다 (앞 → 뒤 → 옆 …) */
    private fun nextLabel(): String =
        CarStore.LABELS.firstOrNull { l -> items.none { it.label == l } } ?: ""

    private fun add(bmp: Bitmap, askLabel: Boolean) {
        val item = Item(null, scale(bmp, 1024), if (askLabel) nextLabel() else "")
        items += item
        renderPhotos()
        if (askLabel) chooseLabel(item)
    }

    private fun chooseLabel(item: Item) {
        val labels = CarStore.LABELS.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("어느 쪽 사진인가요?")
            .setItems(labels) { _, i -> item.label = labels[i]; renderPhotos() }
            .setNegativeButton("표시 안 함") { _, _ -> item.label = ""; renderPhotos() }
            .show()
    }

    private fun photoMenu(item: Item) {
        val opts = arrayOf("앞·뒤·옆 표시 바꾸기", "대표 사진으로 (맨 앞으로)", "이 사진 삭제")
        AlertDialog.Builder(this)
            .setItems(opts) { _, i ->
                when (i) {
                    0 -> chooseLabel(item)
                    1 -> { items.remove(item); items.add(0, item); renderPhotos() }
                    2 -> { items.remove(item); renderPhotos() }
                }
            }.show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun renderPhotos() {
        val strip = findViewById<LinearLayout>(R.id.photoStrip)
        strip.removeAllViews()
        findViewById<TextView>(R.id.photoHint).text =
            if (items.isEmpty()) "사진 (앞·뒤·옆 여러 장 넣을 수 있어요)" else "사진 ${items.size}장"
        if (items.isEmpty()) {
            strip.addView(TextView(this).apply {
                text = "아직 사진이 없어요"
                gravity = Gravity.CENTER
                setTextColor(getColor(R.color.sub))
                setBackgroundColor(getColor(R.color.line))
                layoutParams = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.MATCH_PARENT)
            })
            return
        }
        items.forEachIndexed { idx, item ->
            val box = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.MATCH_PARENT)
                    .apply { marginEnd = dp(8) }
                setOnClickListener { photoMenu(item) }
            }
            box.addView(ImageView(this).apply {
                setImageBitmap(item.bmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
            })
            val tag = listOfNotNull(if (idx == 0) "대표" else null, item.label.ifBlank { null }).joinToString(" · ")
            if (tag.isNotEmpty()) box.addView(TextView(this).apply {
                text = tag
                textSize = 16f
                setTextColor(Color.WHITE)
                setBackgroundColor(if (idx == 0) getColor(R.color.orange) else 0xCC1F1A14.toInt())
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
            })
            strip.addView(box)
        }
    }

    private fun scale(b: Bitmap, max: Int): Bitmap {
        val k = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        return if (k >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true)
    }

    private fun decode(uri: Uri): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1024) s *= 2
        val bmp = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
        }
        // 휴대폰을 세워서 찍은 사진이 눕지 않도록 방향을 맞춥니다.
        val rot = contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (bmp != null && rot != 0f)
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot) }, true)
        else bmp
    } catch (e: Exception) { null }

    private fun save() {
        val name = field(R.id.name).text.toString().trim()
        val plate = field(R.id.plate).text.toString().trim()
        if (name.isEmpty() || plate.isEmpty()) {
            Toast.makeText(this, "이름과 번호판은 꼭 적어 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        val photos = items.map { it ->
            val file = it.file ?: CarStore.writePhoto(this, carId, it.bmp).also { f -> it.file = f }
            Photo(file, it.label)
        }
        val car = Car(
            id = carId, name = name, plate = plate,
            model = field(R.id.model).text.toString().trim(),
            color = field(R.id.color).text.toString().trim(),
            note = field(R.id.note).text.toString().trim(),
            photos = photos,
        )
        CarStore.upsert(this, car)
        Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
        finish()
    }
}
