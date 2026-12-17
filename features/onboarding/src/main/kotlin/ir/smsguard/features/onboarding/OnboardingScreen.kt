package ir.smsguard.features.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.R
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.notification.NotificationAccess
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) : ViewModel() {
    fun isGranted() = NotificationAccess.isGranted(context)

    /** Completes onboarding. Monitor mode stays the default; Active Protection must be enabled explicitly later. */
    fun complete(onDone: () -> Unit) = viewModelScope.launch {
        settings.setOnboardingCompleted(true)
        onDone()
    }
}

private data class Page(val icon: ImageVector, val title: Int, val text: Int)

private val pages = listOf(
    Page(Icons.Filled.Shield, R.string.onb_welcome_title, R.string.onb_welcome_text),
    Page(Icons.Filled.AutoAwesome, R.string.onb_how_title, R.string.onb_how_text),
    Page(Icons.Filled.NotificationsActive, R.string.onb_access_title, R.string.onb_access_text),
    Page(Icons.Filled.Inventory, R.string.onb_keep_title, R.string.onb_keep_text),
    Page(Icons.Filled.ToggleOn, R.string.onb_modes_title, R.string.onb_modes_text),
    Page(Icons.Filled.VerifiedUser, R.string.onb_essential_title, R.string.onb_essential_text),
    Page(Icons.Filled.VolumeUp, R.string.onb_sound_title, R.string.onb_sound_text),
)

@Composable
fun OnboardingRoute(onFinished: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(viewModel.isGranted()) }
    var triedSettings by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = viewModel.isGranted() }
    val total = pages.size + 1
    val pagerState = rememberPagerState { total }
    val scope = rememberCoroutineScope()
    val status = LocalStatusColors.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(16.dp)) {
        Text(
            stringResource(R.string.onb_step, Formatters.number(pagerState.currentPage + 1), Formatters.number(total)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            if (index < pages.size) {
                val p = pages[index]
                PageContent(p.icon, stringResource(p.title), stringResource(p.text))
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    IconCircle(if (granted) Icons.Filled.CheckCircle else Icons.Filled.NotificationsActive)
                    Text(stringResource(R.string.onb_permission_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.onb_permission_text), textAlign = TextAlign.Center)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning, null, tint = if (granted) status.safe else status.suspicious)
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(if (granted) R.string.onb_granted else R.string.onb_not_granted))
                    }
                    if (!granted) {
                        Button(onClick = {
                            triedSettings = true
                            try {
                                context.startActivity(NotificationAccess.settingsIntent(context))
                            } catch (e: ActivityNotFoundException) {
                                runCatching { context.startActivity(NotificationAccess.fallbackSettingsIntent()) }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_grant)) }
                        if (triedSettings) {
                            InfoBanner(stringResource(R.string.onb_restricted_hint))
                            OutlinedButton(onClick = { runCatching { context.startActivity(NotificationAccess.appDetailsIntent(context)) } }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.onb_open_app_info))
                            }
                        }
                    }
                    InfoBanner(stringResource(R.string.onb_battery_hint))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (pagerState.currentPage > 0) {
                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) { Text(stringResource(R.string.onb_previous)) }
            }
            Spacer(Modifier.weight(1f))
            if (pagerState.currentPage < total - 1) {
                Button(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) { Text(stringResource(R.string.onb_next)) }
            } else {
                Button(onClick = { viewModel.complete(onFinished) }) {
                    Text(stringResource(if (granted) R.string.onb_start else R.string.onb_skip_permission))
                }
            }
        }
    }
}

@Composable
private fun IconCircle(icon: ImageVector) {
    Box(Modifier.size(96.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun PageContent(icon: ImageVector, title: String, text: String) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        IconCircle(icon)
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}
