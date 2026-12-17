package ir.smsguard.features.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ir.smsguard.core.common.PersianDigits
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.localization.R

@Composable
fun AboutRoute(versionName: String, contentPadding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(72.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.about_version, PersianDigits.toPersian(versionName)), style = MaterialTheme.typography.bodyMedium)
        SectionCard(title = stringResource(R.string.about_description_title)) { Text(stringResource(R.string.about_description)) }
        SectionCard(title = stringResource(R.string.about_privacy_title)) { Text(stringResource(R.string.about_privacy)) }
        SectionCard(title = stringResource(R.string.about_permissions_title)) { Text(stringResource(R.string.about_permissions)) }
        SectionCard(title = stringResource(R.string.about_limitations_title)) { Text(stringResource(R.string.about_limitations)) }
        Text(stringResource(R.string.about_open_source_fonts), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
