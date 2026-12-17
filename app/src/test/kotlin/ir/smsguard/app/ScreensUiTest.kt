package ir.smsguard.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import ir.smsguard.core.designsystem.component.ChartDay
import ir.smsguard.core.designsystem.theme.SmsGuardTheme
import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.detection.model.DetectionConfig
import ir.smsguard.detection.model.DetectionInput
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.StatisticsSummary
import ir.smsguard.domain.models.StoredMatchedRule
import ir.smsguard.features.dashboard.DashboardScreen
import ir.smsguard.features.dashboard.DashboardState
import ir.smsguard.features.detectionlab.DetectionLabScreen
import ir.smsguard.features.detectionlab.LabState
import ir.smsguard.features.messagedetails.MessageDetailsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Compose UI tests running on the JVM (Robolectric) with native graphics, so they also produce
 * screenshots of the Persian RTL screens in light and dark themes under build/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h860dp-xhdpi")
class ScreensUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val engine = SpamDetectionEngine()
    private val promo = "۴۰۰ تومان تخفیف و ارسال رایگان، ویژه خرید یلدا🍉\n➕تا ۹۹٪ تخفیف شگفت انگیز🔥\nکد: YT4C\nتا امشب\nسوپرمارکت دیجی کالا👇\ndgka.me/YT4C\nلغو11"

    private fun snap(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Themed(dark: Boolean, content: @Composable () -> Unit) = SmsGuardTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.background) { content() }
    }

    @Test
    fun labScreenAnalysesInputAndShowsPersianResult() {
        compose.setContent {
            Themed(false) {
                var state by remember { mutableStateOf(LabState()) }
                DetectionLabScreen(
                    state = state,
                    onSender = { state = state.copy(sender = it) },
                    onBody = { state = state.copy(body = it) },
                    onSensitivity = { state = state.copy(sensitivity = it) },
                    onCheck = {
                        state = state.copy(result = engine.analyze(DetectionInput(state.sender, state.body), DetectionConfig(sensitivity = state.sensitivity)))
                    },
                    onClear = { state = LabState() },
                    contentPadding = PaddingValues(),
                )
            }
        }
        compose.onNodeWithText("بررسی پیامک").assertIsDisplayed()
        compose.onNodeWithTag("lab_body").performTextInput(promo)
        compose.onNodeWithTag("lab_check").performClick()
        compose.onNodeWithTag("lab_result").assertIsDisplayed()
        compose.onNodeWithText("تبلیغاتی").assertIsDisplayed()
        snap("lab_light")
    }

    @Test
    fun labShowsProtectedForOtp() {
        val r = engine.analyze(DetectionInput("Digikala", "کد ورود شما به دیجی‌کالا ۱۲۳۴۵۶ است."), DetectionConfig())
        compose.setContent {
            Themed(true) { DetectionLabScreen(LabState(body = "کد ورود شما به دیجی‌کالا ۱۲۳۴۵۶ است.", result = r), {}, {}, {}, {}, {}, PaddingValues()) }
        }
        compose.onNodeWithText("پیامک ضروری").assertIsDisplayed()
        snap("lab_protected_dark")
    }

    private fun dashboardState() = DashboardState(
        loading = false,
        settings = AppSettings(protectionMode = ProtectionMode.MONITOR, onboardingCompleted = true),
        accessGranted = false,
        summary = StatisticsSummary(analyzed = 42, promotional = 17, dismissed = 0, protected = 9, suspicious = 3, safe = 13, unknown = 0, falsePositives = 0),
        promotionalSenders = 4,
        chart = listOf(ChartDay("۲۰/۹", 3, 5), ChartDay("۲۱/۹", 1, 2), ChartDay("۲۲/۹", 4, 1), ChartDay("۲۳/۹", 0, 3), ChartDay("۲۴/۹", 2, 2), ChartDay("۲۵/۹", 5, 4), ChartDay("۲۶/۹", 2, 4)),
    )

    @Test
    fun dashboardShowsModeAndStatistics() {
        compose.setContent {
            Themed(false) { DashboardScreen(dashboardState(), { true }, {}, {}, {}, {}, {}, {}, {}, PaddingValues()) }
        }
        compose.onNodeWithText("وضعیت محافظت").assertIsDisplayed()
        compose.onNodeWithText("فعال‌سازی دسترسی به اعلان‌ها").assertIsDisplayed()
        compose.onNodeWithText("۴۲").assertIsDisplayed()
        snap("dashboard_light")
    }

    @Test
    fun dashboardDark() {
        compose.setContent {
            Themed(true) { DashboardScreen(dashboardState().copy(accessGranted = true, serviceConnected = true, settings = AppSettings(protectionMode = ProtectionMode.ACTIVE)), { true }, {}, {}, {}, {}, {}, {}, {}, PaddingValues()) }
        }
        compose.onAllNodesWithText("محافظت فعال")[0].assertExists()
        snap("dashboard_dark")
    }

    @Test
    fun messageDetailsExplainsDecision() {
        val r = engine.analyze(DetectionInput("50004000", promo), DetectionConfig(sensitivity = Sensitivity.BALANCED))
        val record = DetectionRecord(
            id = 1, sender = "50004000", senderKey = "50004000", packageName = "com.google.android.apps.messaging", body = promo, bodyStored = true,
            receivedAt = 1_766_000_000_000, classification = r.classification, rawScore = r.rawScore, finalScore = r.finalScore,
            contentScore = r.contentScore, threshold = r.threshold, sensitivity = r.sensitivity, protectionCategory = null,
            reputationScore = r.senderReputationScore, reputationContribution = 0, decisionReason = r.decisionReason,
            dismissalStatus = DismissalStatus.DISMISSED, protectionMode = ProtectionMode.ACTIVE, mainRuleId = "optout_code", mainRuleLabel = null, feedback = null,
            matchedRules = r.matchedRules.map { StoredMatchedRule(it.ruleId, it.label, it.group, it.kind, it.weight, it.appliedWeight, it.matchedText, it.suppressed) },
        )
        check(record.classification == MessageClassification.PROMOTIONAL)
        compose.setContent { Themed(false) { MessageDetailsScreen(record, {}, {}, {}, {}, PaddingValues()) } }
        compose.onNodeWithText("دلیل شناسایی پیامک تبلیغاتی").assertIsDisplayed()
        compose.onNodeWithText("اعلان مسدود شد").assertExists()
        snap("details_light")
    }
}
