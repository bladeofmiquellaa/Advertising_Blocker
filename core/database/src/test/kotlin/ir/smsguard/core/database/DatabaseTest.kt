package ir.smsguard.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ir.smsguard.core.database.entity.DetectionResultEntity
import ir.smsguard.core.database.entity.MatchedRuleEntity
import ir.smsguard.core.database.entity.MessageRecordEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseTest {
    private lateinit var db: SmsGuardDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), SmsGuardDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun message(fp: String, at: Long = 1000) = MessageRecordEntity(0, fp, "pkg", null, "3000", "3000", "body", true, at, at)
    private fun result(id: Long, c: String = "PROMOTIONAL") = DetectionResultEntity(0, id, c, 90, 90, 90, 70, "BALANCED", null, 50, 0, "SCORE_ABOVE_THRESHOLD", "DISMISSED", "ACTIVE", "optout_code", "x", null)

    @Test
    fun `duplicate fingerprints are rejected and cascade delete works`() = runTest {
        val dao = db.messageDao()
        val id = dao.insertDetection(message("a"), { result(it) }, { listOf(MatchedRuleEntity(0, it, "optout_code", "x", "OPT_OUT", "RULE", 80, 80, null, false)) })
        assertNotNull(id)
        assertNull(dao.insertDetection(message("a"), { result(it) }, { emptyList() }))
        assertTrue(dao.exists("a"))
        val row = dao.get(id)!!
        assertEquals(1, dao.matchedRules(row.resultId).size)
        dao.delete(id)
        assertNull(dao.get(id))
        assertEquals(0, dao.matchedRules(row.resultId).size)
    }

    @Test
    fun `statistics counters accumulate`() = runTest {
        val dao = db.statisticsDao()
        dao.ensureDay(10)
        dao.addAnalysis(10, 1, 0, 0, 0, 0, 0, 1, 0, 0)
        dao.ensureDay(10)
        dao.addAnalysis(10, 0, 1, 0, 0, 0, 0, 1, 0, 0)
        dao.addDismissed(10)
        val day = dao.range(10, 10).first().single()
        assertEquals(2, day.analyzed)
        assertEquals(1, day.promotional)
        assertEquals(1, day.protectedCount)
        assertEquals(1, day.dismissed)
        assertEquals(2, day.balancedCount)
    }

    @Test
    fun `top senders and retention`() = runTest {
        val dao = db.messageDao()
        dao.insertDetection(message("1", 100), { result(it) }, { emptyList() })
        dao.insertDetection(message("2", 200), { result(it) }, { emptyList() })
        dao.insertDetection(message("3", 300), { result(it, "SAFE") }, { emptyList() })
        assertEquals(2, dao.topPromotionalSenders(0, 10).first().single().count)
        assertEquals(2, dao.deleteOlderThan(250))
        assertEquals(1, dao.recent(10).first().size)
    }
}
