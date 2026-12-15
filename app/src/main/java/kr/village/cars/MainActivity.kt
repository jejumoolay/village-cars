package kr.village.cars

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {
    private lateinit var updater: Updater

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        fitSystemBars()
        updater = Updater(this)

        findViewById<MaterialButton>(R.id.btnScan).setOnClickListener {
            startActivity(Intent(this, ScanActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnAdd).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnUpdate).setOnClickListener { updater.check(manual = true) }
        findViewById<TextView>(R.id.txtVersion).apply {
            text = "버전 ${BuildConfig.VERSION_NAME}  ·  업데이트 확인"
            setOnClickListener { updater.check(manual = true) }
        }
        // 앱을 켤 때 새 버전이 있는지 조용히 확인합니다.
        updater.check(manual = false)
    }

    override fun onResume() {
        super.onResume()
        render()
        updater.resumePendingInstall()
    }

    private fun render() {
        val cars = CarStore.load(this)
        findViewById<TextView>(R.id.txtCount).text = "마을 차량 ${cars.size}대"
        val list = findViewById<LinearLayout>(R.id.list)
        list.removeAllViews()
        if (cars.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "아직 등록된 차량이 없어요.\n위의 \"+ 차량 등록\"을 눌러 주세요."
                textSize = 17f
                setPadding(8, 60, 8, 60)
                textAlignment = TextView.TEXT_ALIGNMENT_CENTER
            })
            return
        }
        val inf = LayoutInflater.from(this)
        cars.forEach { car ->
            val v = inf.inflate(R.layout.item_car, list, false)
            v.findViewById<TextView>(R.id.name).text = car.name
            v.findViewById<TextView>(R.id.plate).text = car.plate
            v.findViewById<TextView>(R.id.desc).text = listOf(car.desc,
                if (car.photos.size > 1) "사진 ${car.photos.size}장" else "").filter { it.isNotBlank() }.joinToString(" · ")
            CarStore.cover(this, car)?.let { v.findViewById<ImageView>(R.id.img).setImageBitmap(it) }
            v.setOnClickListener {
                startActivity(Intent(this, EditActivity::class.java).putExtra("id", car.id))
            }
            list.addView(v)
        }
    }
}
