package za.co.stratatrace.mobile.ui.feature.inspection

import za.co.stratatrace.mobile.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import za.co.stratatrace.mobile.ui.components.*
import za.co.stratatrace.mobile.ui.theme.*

/** Inspection entry point: an explicit selection is required, never a dummy case. */
@Composable
fun InspectHomeScreen(
    hasSelectedCase: Boolean,
    onResumeCase: () -> Unit,
    onFindStructure: () -> Unit,
    onScanQr: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Carbon)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 22.dp)) {
        ScreenTitle(stringResource(R.string.inspect_title), stringResource(R.string.inspect_subtitle))
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.field_workspace), color = SignalOrange, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(10.dp))
        StCard(containerColor = SurfaceCarbon) {
            Text(stringResource(R.string.start_inspection), color = WarmIvory,
                style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.select_structure_case),
                color = SecondaryText, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.browse_structures), onFindStructure, Modifier.fillMaxWidth())
            Spacer(Modifier.height(7.dp))
            SecondaryButton(stringResource(R.string.scan_asset_qr), onScanQr, Modifier.fillMaxWidth(), BorderCarbon)
        }
        if (hasSelectedCase) {
            Spacer(Modifier.height(18.dp))
            StCard {
                Text(stringResource(R.string.continue_latest_case), color = WarmIvory,
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.return_selected_case),
                    color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                SecondaryButton(stringResource(R.string.resume_inspection), onResumeCase, Modifier.fillMaxWidth(), FieldOlive)
            }
        }
    }
}
