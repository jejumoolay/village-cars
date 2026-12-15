package kr.village.cars

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub 저장소의 최신 릴리스(Releases)를 확인해서, 새 버전 APK를 받아 설치합니다.
 * 릴리스 태그는 "v숫자" 형식이고, 그 숫자가 앱의 versionCode 입니다.
 */
class Updater(private val act: Activity) {
    private val main = Handler(Looper.getMainLooper())
    private var pending: File? = null

    fun check(manual: Boolean) {
        if (manual) toast("새 버전을 확인하는 중…")
        Thread {
            try {
                val c = URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
                    .openConnection() as HttpURLConnection
                c.setRequestProperty("Accept", "application/vnd.github+json")
                c.setRequestProperty("User-Agent", "village-cars-app")
                c.connectTimeout = 10000; c.readTimeout = 10000
                if (c.responseCode != 200) {
                    if (manual) toast("업데이트 정보를 찾지 못했어요")
                    return@Thread
                }
                val j = JSONObject(c.inputStream.bufferedReader().readText())
                val latest = j.optString("tag_name").filter { it.isDigit() }.toIntOrNull() ?: 0
                val assets = j.optJSONArray("assets")
                var url: String? = null
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url")
                }
                main.post {
                    if (latest > BuildConfig.VERSION_CODE && url != null) ask(latest, url!!, j.optString("body"))
                    else if (manual) toast("지금이 최신 버전이에요 (${BuildConfig.VERSION_NAME})")
                }
            } catch (e: Exception) {
                if (manual) toast("인터넷 연결을 확인해 주세요")
            }
        }.start()
    }

    private fun ask(ver: Int, url: String, notes: String) {
        if (act.isFinishing) return
        AlertDialog.Builder(act)
            .setTitle("새 버전이 있어요 (1.$ver)")
            .setMessage(notes.ifBlank { "지금 업데이트할까요?" }.take(600))
            .setPositiveButton("업데이트") { _, _ -> download(url) }
            .setNegativeButton("나중에", null)
            .show()
    }

    private fun download(url: String) {
        val dlg = AlertDialog.Builder(act).setMessage("새 버전 받는 중… 0%").setCancelable(false).show()
        Thread {
            try {
                val dir = File(act.getExternalFilesDir(null), "updates").apply { mkdirs() }
                val out = File(dir, "update.apk")
                var c = URL(url).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", "village-cars-app")
                // GitHub 다운로드는 다른 주소로 넘겨줄 수 있어서 직접 따라갑니다.
                var hops = 0
                while (c.responseCode in 300..399 && hops++ < 5) {
                    val next = c.getHeaderField("Location")
                    c.disconnect()
                    c = URL(next).openConnection() as HttpURLConnection
                    c.setRequestProperty("User-Agent", "village-cars-app")
                }
                val total = c.contentLengthLong
                var done = 0L
                c.inputStream.use { ins ->
                    out.outputStream().use { os ->
                        val buf = ByteArray(64 * 1024)
                        var lastPct = -1
                        while (true) {
                            val n = ins.read(buf); if (n < 0) break
                            os.write(buf, 0, n); done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != lastPct) { lastPct = pct; main.post { dlg.setMessage("새 버전 받는 중… $pct%") } }
                            }
                        }
                    }
                }
                main.post { dlg.dismiss(); install(out) }
            } catch (e: Exception) {
                main.post { dlg.dismiss(); toast("받기에 실패했어요. 다시 시도해 주세요") }
            }
        }.start()
    }

    private fun install(f: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !act.packageManager.canRequestPackageInstalls()) {
            pending = f
            AlertDialog.Builder(act)
                .setMessage("업데이트를 설치하려면 '이 출처 허용'을 한 번 켜 주세요. 켠 뒤 뒤로 가기를 누르면 설치가 이어져요.")
                .setPositiveButton("설정 열기") { _, _ ->
                    act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${act.packageName}")))
                }
                .setNegativeButton("취소", null).show()
            return
        }
        val uri = FileProvider.getUriForFile(act, "${act.packageName}.files", f)
        act.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    /** 설정에서 '이 출처 허용'을 켜고 돌아오면 설치를 이어갑니다. */
    fun resumePendingInstall() {
        val f = pending ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && act.packageManager.canRequestPackageInstalls()) {
            pending = null
            install(f)
        }
    }

    private fun toast(s: String) = main.post { Toast.makeText(act, s, Toast.LENGTH_SHORT).show() }
}
