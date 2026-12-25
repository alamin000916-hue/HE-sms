package bd.schoolerp.smsgateway

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

object Ui {
    fun icon(c: Context, res: Int, tint: Int, sizeDp: Int = 40, padDp: Int = 9) = ImageView(c).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        val p = SmsHelper.dp(c, padDp)
        setPadding(p, p, p, p)
        layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(c, sizeDp), SmsHelper.dp(c, sizeDp))
    }

    /** Puts the screen content above a bottom navigation bar. tab: 0 messages, 1 gateway. */
    fun withNav(a: Activity, content: View, tab: Int): View {
        val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        content.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        root.addView(content)
        root.addView(View(a).apply { setBackgroundColor(SmsHelper.DIVIDER) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, SmsHelper.dp(a, 1)))
        val bar = LinearLayout(a).apply { setBackgroundColor(Color.WHITE) }
        val items = listOf(
            Triple("মেসেজ", R.drawable.ic_chat, MainActivity::class.java),
            Triple("গেটওয়ে", R.drawable.ic_tune, SettingsActivity::class.java)
        )
        items.forEachIndexed { i, item ->
            val color = if (i == tab) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY
            val cell = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, SmsHelper.dp(a, 6), 0, SmsHelper.dp(a, 8))
                setOnClickListener {
                    if (i != tab) {
                        a.startActivity(Intent(a, item.third).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                        @Suppress("DEPRECATION") a.overridePendingTransition(0, 0)
                    }
                }
            }
            val image = icon(a, item.second, color, 30, 3)
            if (i == tab) image.background = SmsHelper.roundedBg(SmsHelper.PRIMARY_SOFT, 15f, context = a)
            image.layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(a, 56), SmsHelper.dp(a, 30))
            cell.addView(image)
            cell.addView(TextView(a).apply {
                text = item.first
                textSize = 11.5f
                gravity = Gravity.CENTER
                setTypeface(null, if (i == tab) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(color)
            })
            bar.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(bar)
        return root
    }
}
