package kr.village.cars

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.util.UUID

class EditActivity : AppCompatActivity() {
    private var editing: Car? = null
    private var newPhoto: Bitmap? = null

    private val shoot = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) setPhoto(bmp)
    }
    private val pick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) decode(uri)?.let { setPhoto(it) }
    }

    private fun field(id: Int) = findViewById<TextInputEditText>(id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        val id = intent.getStringExtra("id")
        editing = id?.let { i -> CarStore.load(this).firstOrNull { it.id == i } }
        editing?.let { c ->
            findViewById<TextView>(R.id.title).text = "차량 정보 고치기"
            field(R.id.name).setText(c.name)
            field(R.id.plate).setText(c.plate)
            field(R.id.model).setText(c.model)
            field(R.id.color).setText(c.color)
            field(R.id.note).setText(c.note)
            CarStore.loadPhoto(this, c.id)?.let { findViewById<ImageView>(R.id.photo).setImageBitmap(it) }
            findViewById<View>(R.id.btnDelete).visibility = View.VISIBLE
        }
        intent.getStringExtra("plate")?.let { field(R.id.plate).setText(it) }

        findViewById<MaterialButton>(R.id.btnShoot).setOnClickListener { shoot.launch(null) }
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

    private fun setPhoto(bmp: Bitmap) {
        newPhoto = scale(bmp, 640)
        findViewById<ImageView>(R.id.photo).setImageBitmap(newPhoto)
    }

    private fun scale(b: Bitmap, max: Int): Bitmap {
        val k = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        return if (k >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true)
    }

    private fun decode(uri: Uri): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 640) s *= 2
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
        }
    } catch (e: Exception) { null }

    private fun save() {
        val name = field(R.id.name).text.toString().trim()
        val plate = field(R.id.plate).text.toString().trim()
        if (name.isEmpty() || plate.isEmpty()) {
            Toast.makeText(this, "이름과 번호판은 꼭 적어 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        val car = Car(
            id = editing?.id ?: UUID.randomUUID().toString(),
            name = name, plate = plate,
            model = field(R.id.model).text.toString().trim(),
            color = field(R.id.color).text.toString().trim(),
            note = field(R.id.note).text.toString().trim(),
        )
        CarStore.upsert(this, car)
        newPhoto?.let { CarStore.savePhoto(this, car.id, it) }
        Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
        finish()
    }
}
