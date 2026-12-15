package kr.village.cars

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Car(
    val id: String,
    val name: String,
    val plate: String,
    val model: String = "",
    val color: String = "",
    val note: String = "",
) {
    val desc: String get() = listOf(color, model).filter { it.isNotBlank() }.joinToString(" ") +
        (if (note.isNotBlank()) " · $note" else "")
}

/** 차량 목록은 이 휴대폰 안(앱 전용 저장공간)에만 저장됩니다. */
object CarStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "cars.json")
    private fun photoDir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }
    fun photoFile(ctx: Context, id: String) = File(photoDir(ctx), "$id.jpg")

    fun load(ctx: Context): List<Car> {
        val f = file(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Car(o.getString("id"), o.optString("name"), o.optString("plate"),
                    o.optString("model"), o.optString("color"), o.optString("note"))
            }.sortedBy { it.name }
        } catch (e: Exception) { emptyList() }
    }

    private fun saveAll(ctx: Context, cars: List<Car>) {
        val arr = JSONArray()
        cars.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("plate", it.plate)
                .put("model", it.model).put("color", it.color).put("note", it.note))
        }
        val tmp = File(ctx.filesDir, "cars.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(ctx))
    }

    fun upsert(ctx: Context, car: Car) {
        val list = load(ctx).filter { it.id != car.id } + car
        saveAll(ctx, list)
    }

    fun delete(ctx: Context, id: String) {
        saveAll(ctx, load(ctx).filter { it.id != id })
        photoFile(ctx, id).delete()
    }

    fun savePhoto(ctx: Context, id: String, bmp: Bitmap) {
        photoFile(ctx, id).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }

    fun loadPhoto(ctx: Context, id: String): Bitmap? {
        val f = photoFile(ctx, id)
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }
}
