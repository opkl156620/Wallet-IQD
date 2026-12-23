package com.waslayn.wallet.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.KycViewModel

@Composable
fun KycScreen(
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
    viewModel: KycViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val uploaded by viewModel.uploaded.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val submitted by viewModel.submitted.collectAsStateWithLifecycle()

    var pendingKind by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val kind = pendingKind
        if (uri != null && kind != null) viewModel.upload(kind, uri)
        pendingKind = null
    }

    val current = (status as? UiState.Success)?.value?.kyc
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("التوثيق", "Verification"), onBack = onBack)
        Spacer(Modifier.height(16.dp))

        when (status) {
            UiState.Loading -> Text(
                rememberL("جارٍ التحميل…", "Loading…"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is UiState.Error -> Text(
                rememberL("تعذّر التحميل. حاول مرة أخرى.", "Could not load. Try again."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            is UiState.Success -> {
                if (current != null && current.status != "pending") {
                    GlassCard {
                        Text(
                            text = when (current.status) {
                                "approved" -> rememberL("تمت الموافقة على التوثيق", "Verification approved")
                                "rejected" -> rememberL("تم رفض التوثيق", "Verification rejected")
                                "correction_requested" -> rememberL("تم طلب تصحيح المستندات", "Document correction requested")
                                "under_review" -> rememberL("قيد المراجعة", "Under review")
                                else -> current.status
                            },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        if (!current.rejection_reason.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = current.rejection_reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        SecondaryButton(
                            text = rememberL("تحديث الحالة", "Refresh status"),
                            onClick = { viewModel.refresh() },
                        )
                    }
                } else {
                    GlassCard {
                        Text(
                            rememberL(
                                "ارفع المستندات الثلاثة. لا تُعرض المحفظة إلا بعد الموافقة.",
                                "Upload all three documents. No wallet is issued until approval.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        listOf(
                            "id_front" to rememberL("بطاقة الهوية — الجهة الأمامية", "ID card — front"),
                            "id_back" to rememberL("بطاقة الهوية — الجهة الخلفية", "ID card — back"),
                            "selfie" to rememberL("صورة شخصية", "Selfie"),
                        ).forEach { (kind, label) ->
                            val done = uploaded[kind] == true
                            PrimaryButton(
                                text = if (done) "✓ $label" else label,
                                onClick = {
                                    pendingKind = kind
                                    picker.launch("image/*")
                                },
                                enabled = !busy,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        if (error != null) {
                            Text(
                                text = error ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        PrimaryButton(
                            text = rememberL("إرسال للمراجعة", "Submit for review"),
                            onClick = { viewModel.submit() },
                            enabled = !busy && uploaded.values.all { it },
                            loading = busy,
                        )
                    }
                }
            }
        }
    }
    if (submitted) {
        onSubmitted()
    }
}
