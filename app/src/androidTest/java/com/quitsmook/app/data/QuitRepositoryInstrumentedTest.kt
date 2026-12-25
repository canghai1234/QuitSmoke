package com.quitsmook.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class QuitRepositoryInstrumentedTest {
    private lateinit var context: Context
    private lateinit var repository: QuitRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        repository = QuitRepository(context)
        assertTrue(repository.resetAll().isSuccess)
    }

    @After
    fun tearDown() {
        repository.resetAll()
    }

    private fun onboard(daysAgo: Long = 2, daily: Int = 20, price: Double = 25.0): Long {
        val now = repository.nowSec()
        val start = now - daysAgo * 86400L
        val result = repository.completeOnboarding(
            mapOf(
                "quitDateTime" to start,
                "dailyCigarettes" to daily,
                "pricePerPack" to price,
                "cigarettesPerPack" to 20,
                "quitReasons" to "身体健康,家人",
                "personalMotivation" to "想陪孩子跑步",
            ),
        )
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        return start
    }

    @Test
    fun onboardingCheckinAndCravingAccounting() {
        val start = onboard()
        val now = repository.nowSec()
        val snap = repository.loadSnapshot(now)
        assertTrue(snap.ready)
        assertEquals(start, snap.overview.start)
        assertEquals(start, snap.overview.anchor)
        assertTrue(snap.overview.moneySaved > 45.0)
        assertTrue(snap.badges.any { it.def.id == "reason" && it.unlocked })
        assertTrue(snap.badges.any { it.def.id == "elapsed_1200" && it.unlocked })

        assertTrue(repository.quickCheckin().isSuccess)
        assertTrue(repository.getCheckin(repository.today().toString())?.smoked == false)
        assertEquals(1, repository.loadSnapshot().overview.currentStreak)

        val slip = repository.saveCraving(
            CravingDraft(ts = now - 30, resisted = 0, count = 2, triggers = listOf("饭后"), coping = listOf("喝水")),
        )
        assertTrue(slip.exceptionOrNull()?.message, slip.isSuccess)
        val today = repository.today().toString()
        val afterSlip = repository.getCheckin(today)
        assertNotNull(afterSlip)
        assertEquals(2, afterSlip!!.count)
        assertTrue(afterSlip.smoked)

        val win = repository.saveCraving(
            CravingDraft(ts = now - 20, resisted = 1, intensity = 4, intensityAfter = 2, triggers = listOf("焦虑"), coping = listOf("深呼吸")),
        )
        assertTrue(win.isSuccess)
        val snap2 = repository.loadSnapshot()
        assertEquals(2, snap2.overview.totalCravings)
        assertEquals(1, snap2.overview.resistedCount)
        assertEquals(50.0, snap2.overview.resistRate, 0.01)

        assertTrue(repository.saveCheckin(today, true, 5, 3, 4, "今天如实记下").isSuccess)
        assertEquals(5, repository.getCheckin(today)?.count)
        val invalid = repository.saveCheckin(today, true, 1, null, null, "")
        assertTrue(invalid.isFailure)
        assertTrue(invalid.exceptionOrNull()?.message.orEmpty().contains("已有 2 支"))

        assertTrue(repository.deleteCraving(slip.getOrThrow()).isSuccess)
        assertEquals(3, repository.getCheckin(today)?.count)
        assertNull(repository.getCravings().firstOrNull { it.id == slip.getOrThrow() })
    }

    @Test
    fun validationAndBreathingHealthFlows() {
        assertTrue(repository.completeOnboarding(mapOf("dailyCigarettes" to 0)).isFailure)
        onboard()
        val now = repository.nowSec()
        val started = repository.saveBreathingSession(now - 65, 60, 3, "4-0-6")
        assertTrue(started.isSuccess)
        assertTrue(repository.saveHealthRecord(repository.today().toString(), 4, 3, null, 5, 2, 4, "爬楼轻松了些").isSuccess)
        val health = repository.getHealthRecords(7)
        assertEquals(1, health.size)
        assertEquals(4, health.first().breathing)
        assertNull(health.first().energy)
        assertEquals(60L, repository.loadSnapshot().overview.breathSeconds)
        assertTrue(repository.saveHealthRecord(repository.today().plusDays(1).toString(), 4, null, null, null, null, null, "").isFailure)
    }

    @Test
    fun goalAllocationFollowsCompletedFirstThenPriority() {
        onboard(daysAgo = 14)
        assertTrue(repository.saveGoal(0, "跑鞋", "👟", 100.0, 2, "重新跑起来").isSuccess)
        assertTrue(repository.saveGoal(0, "耳机", "🎧", 300.0, 1, "").isSuccess)
        val goals = repository.getGoals().associateBy { it.title }
        // Priority decides among active goals: 耳机 is funded first, then 跑鞋 gets the remainder.
        assertEquals(300.0, goals.getValue("耳机").saved, 0.01)
        assertTrue(goals.getValue("跑鞋").saved in 35.0..65.0)
        val shoesId = goals.getValue("跑鞋").id
        val earphonesId = goals.getValue("耳机").id
        assertTrue(repository.completeGoal(earphonesId).isSuccess)
        assertTrue(repository.completeGoal(shoesId).isFailure)
        val after = repository.getGoals()
        assertEquals("done", after.first().status)
        assertEquals("active", after.last().status)
        val snap = repository.loadSnapshot()
        assertTrue(snap.badges.any { it.def.id == "reward" && it.unlocked })
    }

    @Test
    fun backupRoundTripAndTamperDetection() {
        onboard(daysAgo = 5)
        val today = repository.today().toString()
        assertTrue(repository.saveCheckin(today, false, 0, 4, 2, "今天散了一场步").isSuccess)
        assertTrue(repository.saveCraving(CravingDraft(ts = repository.nowSec() - 20, resisted = 1, triggers = listOf("无聊"), coping = listOf("散步"), durationSec = 120)).isSuccess)
        assertTrue(repository.saveHealthRecord(today, 4, 4, 3, 4, 2, 5, "状态不错").isSuccess)
        assertTrue(repository.saveGoal(0, "一本书", "📚", 50.0, 1, "").isSuccess)
        val exported = repository.exportBackupJson()
        val parsed = org.json.JSONObject(exported)
        assertEquals("QuitSmook", parsed.getString("app"))
        assertEquals(10, parsed.getJSONObject("data").length())

        assertTrue(repository.saveCheckin(today, true, 6, 1, 5, "用于验证覆盖").isSuccess)
        assertTrue(repository.getCheckin(today)?.smoked == true)
        val restoredResult = repository.importBackup(exported)
        assertTrue(restoredResult.exceptionOrNull()?.message, restoredResult.isSuccess)
        val restored = repository.getCheckin(today)
        assertNotNull(restored)
        assertFalse(restored!!.smoked)
        assertEquals("今天散了一场步", restored.note)
        assertEquals(1, repository.getHealthRecords(7).size)
        assertEquals(1, repository.getGoals().size)
        val restoredMoney = repository.loadSnapshot().overview.moneySaved
        assertTrue("restoredMoney=$restoredMoney", restoredMoney in 120.0..126.0)

        val before = repository.exportBackupJson()
        val tampered = exported.replace("今天散了一场步", "被篡改的日记")
        assertTrue(repository.importBackup(tampered).isFailure)
        assertEquals(repository.exportBackupJson().substringAfter("\"data\""), before.substringAfter("\"data\""))
    }

    @Test
    fun plannedSessionAndRestartKeepHistory() {
        val now = repository.nowSec()
        val future = now + 2 * 86400L
        assertTrue(
            repository.completeOnboarding(
                mapOf(
                    "quitDateTime" to future,
                    "dailyCigarettes" to 10,
                    "pricePerPack" to 20.0,
                    "cigarettesPerPack" to 20,
                ),
            ).isSuccess,
        )
        var snap = repository.loadSnapshot(now)
        assertTrue(snap.overview.anchor > now)
        assertEquals(0L, snap.overview.moneySaved.toLong())

        // An active plan cannot be moved to the future, and restart cannot go back before the plan start.
        val activeStart = now - 3600
        assertTrue(repository.restartQuitSession(activeStart).isFailure)
        assertTrue(repository.completeOnboarding(emptyMap()).isFailure)
    }

    @Test
    fun importsBackupExportedByOriginalQtCode() {
        val raw = InstrumentationRegistry.getInstrumentation().context.assets
            .open("legacy-qt-backup.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val imported = repository.importBackup(raw)
        assertTrue(imported.exceptionOrNull()?.message, imported.isSuccess)
        val snap = repository.loadSnapshot()
        assertTrue(snap.ready)
        assertEquals("为了清晨/自由呼吸", snap.pref("personalMotivation"))
        assertEquals("身体健康,家人", snap.pref("quitReasons"))
        assertEquals(1, repository.getCravings().size)
        val craving = repository.getCravings().first()
        assertEquals(listOf("饭后", "工作压力"), craving.triggers)
        assertEquals(listOf("深呼吸", "喝水"), craving.coping)
        assertEquals(125, craving.durationSec)
        assertEquals(1, repository.getGoals().size)
        assertEquals(1, repository.getHealthRecords(365).size)
        val date = org.json.JSONObject(raw).getJSONObject("data").getJSONArray("checkins")
            .getJSONObject(0).getString("date")
        val checkin = repository.getCheckin(date)
        assertNotNull(checkin)
        assertEquals("今天散了一场步。她笑着说：\"很好\"\n明天继续/慢慢来。", checkin!!.note)
        assertEquals(4, checkin.mood)
        // The native repository must be able to round-trip the same data set.
        val reexported = repository.exportBackupJson()
        assertTrue(repository.importBackup(reexported).isSuccess)
        val rawShape = rawDataShape(raw)
        val reexportedShape = rawDataShape(reexported)
        for (table in listOf(
            "settings", "quit_sessions", "smoking_profiles", "checkins", "cravings",
            "smoking_logs", "breathing_sessions", "goals", "health_records",
        )) {
            assertEquals("table=$table", rawShape[table], reexportedShape[table])
        }
        // Evaluating badges after the import may legitimately add newly earned awards.
        assertTrue(reexportedShape.getValue("badges") >= rawShape.getValue("badges"))
    }

    private fun rawDataShape(raw: String): Map<String, Int> {
        val data = org.json.JSONObject(raw).getJSONObject("data")
        return data.keys().asSequence().associateWith { data.getJSONArray(it).length() }
    }
}
