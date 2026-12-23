package com.waslayn.admin.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.admin.ui.QrUtil
import com.waslayn.admin.ui.components.AdminTextField
import com.waslayn.admin.ui.components.GlassCard
import com.waslayn.admin.ui.components.PrimaryButton
import com.waslayn.admin.ui.components.ScreenHeader
import com.waslayn.admin.viewmodel.EnrollViewModel

@Composable
fun EnrollScreen(
    onDone: () -> Unit,
    viewModel: EnrollViewModel = hiltViewModel(),
) {
    val secret by viewModel.secret.collectAsStateWithLifecycle()
    val otpauthUri by viewModel.otpauthUri.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    var code by remember { mutableStateOf("") }

    LaunchedEffect(done) { if (done) onDone() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = "تفعيل التحقق بخطوتين (TOTP)")
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                "امسح رمز QR بتطبيق مصادقة (Google Authenticator أو Authy)، ثم أدخل رمز التحقق.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null) {
                value = otpauthUri?.let { QrUtil.encode(it) }
            }
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "رمز QR لتفعيل TOTP",
                    modifier = Modifier
                        .size(240.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            Spacer(Modifier.height(12.dp))
            if (secret != null) {
                Text(
                    text = "المفتاح: $secret",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            AdminTextField(
                value = code,
                onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
                label = "رمز التحقق",
                keyboardType = KeyboardType.NumberPassword,
                ltr = true,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "تأكيد التفعيل",
                onClick = { viewModel.confirm(code) },
                enabled = code.length == 6,
                loading = busy,
            )
        }
    }
}
