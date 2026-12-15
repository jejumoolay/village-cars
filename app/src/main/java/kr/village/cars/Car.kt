package kr.village.cars

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** 차량 사진 한 장. label: "앞", "뒤", "옆" 등 (비어 있어도 됨) */
data class Photo(val file: String, val label: String = "")

data class Car(
    val id: String,
    val name: String,
    val plate: String,
    val model: String = "",
    val color: String = "",
    val note: String = "",
    val photos: List<Photo> = emptyList(),
) {
    val desc: String get() = listOf(color, model).filter { it.isNotBlank() }.joinToString(" ") +
        (if (note.isNotBlank()) " · $note" else "")
}

/** 차량 목록은 이 휴대폰 안(앱 전용 저장공간)에만 저장됩니다. */
object CarStore {
    val LABELS = listOf("앞", "뒤", "옆", "왼쪽", "오른쪽", "번호판", "기타")

    private fun file(ctx: Context) = File(ctx.filesDir, "cars.json")
    private fun photoDir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }
    fun photoFile(ctx: Context, name: String) = File(photoDir(ctx), name)

    fun load(ctx: Context): List<Car> {
        val f = file(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                val id = o.getString("id")
                val ps = o.optJSONArray("photos")
                val photos = if (ps != null) {
                    (0 until ps.length()).map { i ->
                        val p = ps.getJSONObject(i)
                        Photo(p.getString("file"), p.optString("label"))
                    }
                } else {
                    // 예전 버전(사진 1장)에서 저장한 사진도 그대로 보여 줍니다.
                    if (photoFile(ctx, "$id.jpg").exists()) listOf(Photo("$id.jpg")) else emptyList()
                }
                Car(id, o.optString("name"), o.optString("plate"),
                    o.optString("model"), o.optString("color"), o.optString("note"), photos)
            }.sortedBy { it.name }
        } catch (e: Exception) { emptyList() }
    }

    private fun saveAll(ctx: Context, cars: List<Car>) {
        val arr = JSONArray()
        cars.forEach { c ->
            val ps = JSONArray()
            c.photos.forEach { ps.put(JSONObject().put("file", it.file).put("label", it.label)) }
            arr.put(JSONObject().put("id", c.id).put("name", c.name).put("plate", c.plate)
                .put("model", c.model).put("color", c.color).put("note", c.note).put("photos", ps))
        }
        val tmp = File(ctx.filesDir, "cars.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(ctx))
    }

    fun upsert(ctx: Context, car: Car) {
        val old = load(ctx).firstOrNull { it.id == car.id }
        // 지운 사진 파일은 정리합니다.
        val keep = car.photos.map { it.file }.toSet()
        old?.photos?.filter { it.file !in keep }?.forEach { photoFile(ctx, it.file).delete() }
        saveAll(ctx, load(ctx).filter { it.id != car.id } + car)
    }

    fun delete(ctx: Context, id: String) {
        load(ctx).firstOrNull { it.id == id }?.photos?.forEach { photoFile(ctx, it.file).delete() }
        saveAll(ctx, load(ctx).filter { it.id != id })
    }

    /** 새 사진을 파일로 저장하고 파일 이름을 돌려줍니다. */
    fun writePhoto(ctx: Context, carId: String, bmp: Bitmap): String {
        val name = "${carId}_${UUID.randomUUID().toString().take(8)}.jpg"
        photoFile(ctx, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return name
    }

    fun loadPhoto(ctx: Context, name: String): Bitmap? {
        val f = photoFile(ctx, name)
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }

    /** 목록·결과 화면에 보여 줄 대표 사진(첫 번째 사진) */
    fun cover(ctx: Context, car: Car): Bitmap? = car.photos.firstOrNull()?.let { loadPhoto(ctx, it.file) }
}
