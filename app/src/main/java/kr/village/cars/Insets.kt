package kr.village.cars

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Android 15부터 앱 화면이 상태바·내비게이션 바 밑까지 깔립니다.
 * 버튼이 가려지지 않도록 화면 둘레에 그만큼 여백을 줍니다 (키보드가 올라오면 키보드만큼도).
 */
fun Activity.fitSystemBars() {
    val root = (findViewById<ViewGroup>(android.R.id.content)).getChildAt(0) ?: return
    val l = root.paddingLeft; val t = root.paddingTop; val r = root.paddingRight; val b = root.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(root) { v: View, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + maxOf(bars.bottom, ime.bottom))
        WindowInsetsCompat.CONSUMED
    }
    ViewCompat.requestApplyInsets(root)
}
