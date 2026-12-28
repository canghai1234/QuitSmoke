package com.quitsmook.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import com.quitsmook.app.widget.WidgetUpdater
import java.io.File

/**
 * Opt-in screenshot/demo fixture. It is skipped in normal test runs and only
 * runs when `-e seedDemo true` is passed to the instrumentation runner.
 */
@RunWith(AndroidJUnit4::class)
class DemoDataSeederTest {
    @Test
    fun seedRichDemo() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Only run when -e seedDemo true is supplied", args.getString("seedDemo") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = QuitRepository(context)
        assertTrue(repo.resetAll().isSuccess)
        val now = repo.nowSec()
        if (args.getString("longTerm") == "true") {
            repo.completeOnboarding(mapOf("quitDateTime" to now - 824L * 86400 - 12806, "estimateEnabled" to false)).getOrThrow()
            return
        }
        val start = now - 128L * 86400L - 3L * 3600L - 15L * 60L - 20L
        assertTrue(
            repo.completeOnboarding(
                mapOf(
                    "quitDateTime" to start,
                    "dailyCigarettes" to 20,
                    "pricePerPack" to 25.0,
                    "cigarettesPerPack" to 20,
                    "smokingYears" to 8,
                    "quitReasons" to "身体健康,家人,省钱,运动",
                    "personalMotivation" to "我想陪孩子跑完第一个五公里，也想把清晨的空气，重新闻得清清楚楚。",
                ),
            ).isSuccess,
        )
        val today = repo.today(now)
        val noSmokeNotes = listOf(
            "今天饭后去楼下走了十分钟，回来就不那么想抽了。",
            "同事递烟的时候，我说了句「先不抽了」，比想象中轻松。",
            "早晨的空气有点凉，呼吸很舒服。",
            "给自己泡了一杯茶，慢慢喝完了。",
            "开会前有点烦，先做了三次深呼吸，居然真的缓下来了。",
        )
        for (day in 1..120) {
            if (day % 9 == 0) continue
            val date = today.minusDays(day.toLong()).toString()
            if (day % 17 == 0) {
                assertTrue(
                    repo.saveCheckin(
                        date, true, if (day % 2 == 0) 2 else 3, 2, 5,
                        "今天没忍住。不过我没有责怪自己，明天继续认真记录。",
                    ).isSuccess,
                )
            } else {
                val note = if (day % 5 == 0 || day % 7 == 0 || day % 11 == 0) {
                    noSmokeNotes[day % noSmokeNotes.size]
                } else ""
                assertTrue(
                    repo.saveCheckin(
                        date, false, 0,
                        listOf(4, 4, 5, 3, 4, 5, 4, 3)[day % 8],
                        listOf(2, 1, 3, 2, 1, 4, 2)[day % 7],
                        note,
                    ).isSuccess,
                )
            }
        }

        val triggersPool = listOf("饭后", "工作压力", "无聊", "咖啡", "情绪低落", "朋友聚会", "熬夜")
        val copingPool = listOf("深呼吸", "喝水", "散步", "离开吸烟环境", "听音乐", "刷牙", "延迟5分钟")
        val cravingNotes = listOf(
            "先离开了一下工位，去茶水间喝了杯水，回来那股劲就过去了。",
            "饭后特别想抽，下楼走了一圈，上来时已经不太想了。",
            "这次没扛住。记下来，下次试试先刷牙。",
            "",
        )
        for (i in 0 until 16) {
            val daysAgo = 2L + i * 2L
            val ts = now - daysAgo * 86400L - 3800L - i * 900L
            val slip = i == 2 || i == 9 || i == 13
            val pending = i == 15
            val resisted: Int? = when {
                pending -> null
                slip -> 0
                else -> 1
            }
            assertTrue(
                repo.saveCraving(
                    CravingDraft(
                        ts = ts,
                        intensity = if (slip) 5 else listOf(4, 3, 4, 2, 5, 3)[i % 6],
                        intensityAfter = if (slip) 4 else listOf(2, 1, 2, 1, 3, 2)[i % 6],
                        triggers = listOf(triggersPool[i % triggersPool.size], triggersPool[(i + 2) % triggersPool.size]).distinct(),
                        coping = listOf(copingPool[i % copingPool.size], copingPool[(i + 3) % copingPool.size]).distinct(),
                        resisted = resisted,
                        durationSec = 90 + i * 20,
                        mood = when {
                            slip -> 2
                            else -> listOf(4, 3, 4, 4, 5, 3)[i % 6]
                        },
                        source = "rescue",
                        note = if (slip) cravingNotes[2] else cravingNotes[i % 2],
                        count = if (slip) 1 + i % 2 else 1,
                    ),
                ).isSuccess,
            )
        }
        // A few days with two check-ins make the trend chart easier to read.
        for (i in 0 until 4) {
            assertTrue(
                repo.saveCraving(
                    CravingDraft(
                        ts = now - (4L + i * 6L) * 86400L - 5200L - i * 300L,
                        intensity = 3,
                        intensityAfter = 1,
                        triggers = listOf("饭后", "无聊"),
                        coping = listOf("深呼吸", "喝水"),
                        resisted = 1,
                        durationSec = 80,
                        mood = 4,
                        source = "rescue",
                        note = "",
                    ),
                ).isSuccess,
            )
        }

        val breathDays = listOf(2, 4, 7, 10, 13, 16, 20, 24, 28, 35, 42, 50, 62, 76)
        breathDays.forEachIndexed { index, day ->
            assertTrue(
                repo.saveBreathingSession(
                    startTs = now - day * 86400L - 1600L,
                    durationSec = 75 + (index % 4) * 30,
                    cycleCount = 4 + (index % 4),
                    mode = listOf("4-0-6", "4-0-4", "4-7-8")[index % 3],
                ).isSuccess,
            )
        }
        repo.saveBreathingSession(now - 5 * 86400L, 20, 0, "4-0-6")

        assertTrue(repo.saveGoal(0, "一束给自己买的花", "🌱", 120.0, 1, "庆祝第一个无烟月。").isSuccess)
        assertTrue(repo.saveGoal(0, "一双舒服的跑鞋", "👟", 1000.0, 1, "重新跑起来，感受风。").isSuccess)
        assertTrue(repo.saveGoal(0, "周末温泉小旅行", "✈️", 1800.0, 2, "两天一夜，只带一本书。").isSuccess)
        assertTrue(repo.saveGoal(0, "降噪耳机", "🎧", 2400.0, 3, "").isSuccess)
        val flower = repo.getGoals().firstOrNull { it.title == "一束给自己买的花" }
        if (flower != null) repo.completeGoal(flower.id)

        val recordDays = listOf(0, 3, 6, 9, 12, 15, 18, 21, 24, 27, 30)
        recordDays.forEachIndexed { index, day ->
            val date = today.minusDays(day.toLong()).toString()
            val note = when (day) {
                0 -> "爬楼梯没那么喘了，早晨的空气有青草味。"
                3 -> "昨晚睡得沉，今天早上醒来没有以前那种口干。"
                9 -> "饭后还是会想抽，不过散步回来好多了。"
                21 -> "同事说我气色好了一些。"
                else -> ""
            }
            assertTrue(
                repo.saveHealthRecord(
                    date = date,
                    breathing = 4 + (index % 2),
                    sleep = 3 + (index % 2),
                    energy = 4,
                    exercise = 3 + (index % 2),
                    cough = if (day <= 3) 2 else 3,
                    taste = 4 + (index % 2),
                    note = note,
                ).isSuccess,
            )
        }
        repo.loadSnapshot()
        repo.loadSnapshot()
        repo.createWeeklySnapshotIfNeeded()
        if (args.getString("exportWidgets") == "true") {
            val snap = repo.loadSnapshot().let { current ->
                current.copy(prefs = current.prefs + ("widgetTheme" to args.getString("previewTheme","light")))
            }
            val names = listOf("compact", "summary", "quick", "growth", "urge", "badge", "health")
            val density = context.resources.displayMetrics.density
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                WidgetUpdater.providers.forEachIndexed { i, provider ->
                    val width = ((if (i == 1 || i == 2) 336 else 160) * density).toInt()
                    val height = ((if (i == 2) 76 else 160) * density).toInt()
                    val widget = WidgetUpdater.render(context, repo, snap, -1, provider, (height/density).toInt(), (width/density).toInt())
                        .apply(context, FrameLayout(context))
                    widget.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
                    widget.layout(0, 0, width, height)
                    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    widget.draw(Canvas(image))
                    File(context.getExternalFilesDir(null), "preview_${names[i]}.png").outputStream().use {
                        image.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
    }
}
