package com.waslayn.admin.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.waslayn.admin.ui.components.EmptyState
import com.waslayn.admin.ui.components.ErrorState
import com.waslayn.admin.ui.components.GlassCard
import com.waslayn.admin.ui.components.PrimaryButton
import com.waslayn.admin.ui.components.Row2
import com.waslayn.admin.ui.components.ScreenHeader
import com.waslayn.admin.ui.components.SecondaryButton
import com.waslayn.admin.ui.components.formatIqd
import com.waslayn.admin.viewmodel.ChannelsViewModel
import com.waslayn.admin.viewmodel.DepositsQueueViewModel
import com.waslayn.admin.viewmodel.FeesViewModel
import com.waslayn.admin.viewmodel.KycQueueViewModel
import com.waslayn.admin.viewmodel.LoadState
import com.waslayn.admin.viewmodel.ProductsViewModel
import com.waslayn.admin.viewmodel.SupportViewModel
import com.waslayn.admin.viewmodel.UsersViewModel
import com.waslayn.admin.viewmodel.WithdrawalsQueueViewModel
import com.waslayn.admin.viewmodel.AuditViewModel

@Composable
private fun Scaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = title, onBack = onBack)
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable
fun KycQueueScreen(
    onBack: () -> Unit,
    viewModel: KycQueueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    Scaffold("التوثيق", onBack) {
        if (message != null) {
            Text(message ?: "", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
        }
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا طلبات معلّقة.")
                else current.value.forEach { request ->
                    GlassCard {
                        Row2("الاسم", request.profiles?.full_name ?: "")
                        Spacer(Modifier.height(6.dp))
                        Row2("البريد", request.profiles?.email ?: "")
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(text = "موافقة", onClick = { viewModel.approve(request.id) })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(text = "رفض", onClick = { viewModel.reject(request.id, "رفض يدوي") })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = "طلب تصحيح",
                            onClick = { viewModel.correction(request.id, "يرجى إعادة رفع المستندات") },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun DepositsQueueScreen(
    onBack: () -> Unit,
    viewModel: DepositsQueueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    Scaffold("الإيداعات", onBack) {
        if (message != null) {
            Text(message ?: "", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
        }
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا إيداعات معلّقة.")
                else current.value.forEach { deposit ->
                    GlassCard {
                        Row2("المبلغ", "${formatIqd(deposit.amount)} د.ع")
                        Spacer(Modifier.height(6.dp))
                        Row2("البريد", deposit.profiles?.email ?: "")
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(text = "موافقة", onClick = { viewModel.approve(deposit.id) })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(text = "رفض", onClick = { viewModel.reject(deposit.id, "رفض يدوي") })
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun WithdrawalsQueueScreen(
    onBack: () -> Unit,
    viewModel: WithdrawalsQueueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    Scaffold("السحوبات", onBack) {
        if (message != null) {
            Text(message ?: "", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
        }
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا سحوبات معلّقة.")
                else current.value.forEach { w ->
                    GlassCard {
                        Row2("المبلغ", "${formatIqd(w.amount)} د.ع")
                        Spacer(Modifier.height(6.dp))
                        Row2("الوجهة", w.destination)
                        Spacer(Modifier.height(6.dp))
                        Row2("الحالة", w.status)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(text = "بدء الصرف", onClick = { viewModel.startPayout(w.id) })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(text = "تسوية نجاح", onClick = { viewModel.settle(w.id, "success") })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(text = "تسوية فشل", onClick = { viewModel.settle(w.id, "failed") })
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun UsersScreen(
    onBack: () -> Unit,
    viewModel: UsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    Scaffold("المستخدمون", onBack) {
        if (message != null) {
            Text(message ?: "", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
        }
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا مستخدمين.")
                else current.value.forEach { user ->
                    GlassCard {
                        Row2("الاسم", user.full_name)
                        Spacer(Modifier.height(6.dp))
                        Row2("البريد", user.email)
                        Spacer(Modifier.height(6.dp))
                        Row2("الدور / الحالة", "${user.role} / ${user.status}")
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(text = "تأكيد البريد", onClick = { viewModel.verifyEmail(user.id) })
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = if (user.status == "suspended") "رفع التعليق" else "تعليق الحساب",
                            onClick = {
                                viewModel.setStatus(user.id, if (user.status == "suspended") "verified" else "suspended")
                            },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun ProductsScreen(
    onBack: () -> Unit,
    viewModel: ProductsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold("المنتجات", onBack) {
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا منتجات.")
                else current.value.forEach { product ->
                    GlassCard {
                        Row2("العنوان", product.title_ar)
                        Spacer(Modifier.height(6.dp))
                        Row2("السعر", "${formatIqd(product.price)} د.ع")
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = if (product.is_active) "تعطيل" else "تفعيل",
                            onClick = { viewModel.toggle(product.id, !product.is_active) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun ChannelsScreen(
    onBack: () -> Unit,
    viewModel: ChannelsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold("القنوات", onBack) {
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                current.value.forEach { channel ->
                    GlassCard {
                        Row2("القناة", channel.name_ar)
                        Spacer(Modifier.height(6.dp))
                        Row2("النوع", channel.kind)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = if (channel.is_enabled) "تعطيل القناة" else "تفعيل القناة",
                            onClick = { viewModel.toggle(channel.id, !channel.is_enabled) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun FeesScreen(
    onBack: () -> Unit,
    viewModel: FeesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var service by remember { mutableStateOf("transfer") }
    var kind by remember { mutableStateOf("fixed") }
    var fixed by remember { mutableStateOf("500") }
    Scaffold("الرسوم", onBack) {
        GlassCard {
            Text("إضافة قاعدة رسوم", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Row {
                listOf("transfer", "deposit", "withdrawal", "order").forEach { s ->
                    androidx.compose.material3.TextButton(
                        onClick = { service = s },
                    ) { Text(s, color = if (service == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            Row {
                listOf("zero", "fixed", "percent").forEach { k ->
                    androidx.compose.material3.TextButton(
                        onClick = { kind = k },
                    ) { Text(k, color = if (kind == k) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            com.waslayn.admin.ui.components.AdminTextField(
                value = fixed,
                onValueChange = { fixed = it.filter { c -> c.isDigit() } },
                label = "القيمة (ثابتة أو نسبة %)",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                ltr = true,
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "إضافة القاعدة",
                onClick = {
                    val v = fixed.toLongOrNull() ?: 0
                    viewModel.create(service, kind, if (kind == "fixed") v else null, if (kind == "percent") v.toDouble() else null)
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        when (val current = state) {
            LoadState.Loading -> Unit
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> current.value.forEach { fee ->
                GlassCard {
                    Row2("الخدمة", fee.service)
                    Spacer(Modifier.height(6.dp))
                    Row2("النوع", fee.kind)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun SupportScreen(
    onBack: () -> Unit,
    viewModel: SupportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold("الدعم", onBack) {
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا تذاكر.")
                else current.value.forEach { ticket ->
                    var reply by remember { mutableStateOf("") }
                    GlassCard {
                        Row2("العنوان", ticket.title)
                        Spacer(Modifier.height(6.dp))
                        Row2("الحالة", ticket.status)
                        Spacer(Modifier.height(12.dp))
                        com.waslayn.admin.ui.components.AdminTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            label = "الرد",
                            singleLine = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(
                            text = "إرسال الرد",
                            onClick = { viewModel.reply(ticket.id, reply) },
                            enabled = reply.isNotBlank(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun AuditScreen(
    onBack: () -> Unit,
    viewModel: AuditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold("سجل التدقيق", onBack) {
        when (val current = state) {
            LoadState.Loading -> GlassCard { Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge) }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                if (current.value.isEmpty()) EmptyState("لا إدخالات بعد.")
                else current.value.forEach { entry ->
                    GlassCard {
                        Row2("الإجراء", entry.action)
                        Spacer(Modifier.height(6.dp))
                        Row2("الهدف", "${entry.target_type ?: ""} ${entry.target_id ?: ""}")
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
