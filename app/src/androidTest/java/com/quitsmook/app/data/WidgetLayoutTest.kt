package com.quitsmook.app.data

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quitsmook.app.R
import com.quitsmook.app.widget.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetLayoutTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repo = QuitRepository(context)
    private val now = repo.nowSec()

    private fun measure(root: View, width: Int, height: Int) {
        val dp = root.resources.displayMetrics.density
        fun exact(n: Int) = View.MeasureSpec.makeMeasureSpec((n*dp).toInt(), View.MeasureSpec.EXACTLY)
        root.measure(exact(width), exact(height))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
    }

    @Test fun textFitsAtDifferentSizes() {
        val errors = mutableSetOf<String>()
        val snapshot = AppSnapshot(ready=true,overview=Overview(start=now-86400L*12000,anchor=now-86400L*12000-76260,
            moneySaved=999999.0,cigarettesAvoided=123456))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (factor in listOf(1f,1.5f)) {
                val ctx = context.createConfigurationContext(Configuration(context.resources.configuration).apply { fontScale=factor })
                val snap = snapshot.copy(prefs=mapOf("widgetTheme" to if (factor==1f) "light" else "dark"))
                for ((i,provider) in WidgetUpdater.providers.withIndex()) {
                    val sizes = when (provider) {
                        SummaryWidgetProvider::class.java -> listOf(250 to 110, 256 to 200, 336 to 160, 396 to 120)
                        QuickWidgetProvider::class.java -> listOf(250 to 46, 336 to 76)
                        else -> listOf(110 to 110, 132 to 132, 160 to 160, 200 to 110)
                    }
                    val anchors = if(provider==HealthWidgetProvider::class.java)
                        CoastContent.get(ctx).timeline.map { now-it.start } else listOf(snap.overview.anchor)
                    for (anchor in anchors) for ((w,h) in sizes) {
                        val test = snap.copy(overview=snap.overview.copy(anchor=anchor))
                        val view=WidgetUpdater.render(ctx,repo,test,-200-i,provider,h,w).apply(ctx,FrameLayout(ctx))
                        measure(view,w,h)
                        fun check(v: View) {
                            if (v.visibility != View.VISIBLE) return
                            if (v is TextView && v.text.isNotEmpty()) {
                                val layout = v.layout
                                if (v.bottom > (v.parent as View).height || v.right > (v.parent as View).width ||
                                    v.measuredHeight < layout.height + v.paddingTop + v.paddingBottom ||
                                    (0 until layout.lineCount).any { layout.getEllipsisCount(it)>0 || layout.getLineMax(it) > layout.width+1 }) {
                                    errors += "${provider.simpleName} $w×$h scale $factor: ${v.text} (${v.width}×${v.height}, text ${layout.width}×${layout.height}, ${(0 until layout.lineCount).map { layout.getLineMax(it) to layout.getEllipsisCount(it) }}, ${v.bottom}/${(v.parent as View).height})"
                                }
                            }
                            if (v is ViewGroup) for (j in 0 until v.childCount) check(v.getChildAt(j))
                        }
                        check(view)
                    }
                }
            }
        }
        assertTrue(errors.take(12).joinToString("\n"),errors.isEmpty())
    }

    @Test fun reapplyDoesNotRetainOldClockOrAmounts() {
        val snapshot = AppSnapshot(ready=true, overview=Overview(start=now-1234567,anchor=now-1234567, moneySaved=425.0))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val provider = SummaryWidgetProvider::class.java
            fun render(s: AppSnapshot) = WidgetUpdater.render(context,repo,s,-311,provider)
            val view = render(snapshot).apply(context,FrameLayout(context))
            val detail = view.findViewById<TextView>(R.id.coastDetail)
            val timer = view.findViewById<View>(R.id.coastInlineTimer)
            assertTrue(detail.text.contains("425"))
            assertEquals(View.VISIBLE,timer.visibility)
            render(snapshot.copy(prefs=mapOf("widgetPrivacy" to "1"))).reapply(context,view)
            assertFalse(detail.text.contains("425"))
            render(AppSnapshot()).reapply(context,view)
            assertEquals(View.GONE,timer.visibility)
            assertEquals(View.GONE,detail.visibility)
        }
    }
}
