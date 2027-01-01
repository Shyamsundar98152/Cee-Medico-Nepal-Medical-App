package com.example.feature.subscription

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.NepalTime
import com.example.core.design.AccountStatusBadge
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.StatusPill
import com.example.data.di.AppContainer
import com.example.domain.model.PaymentConfig
import com.example.domain.model.SubscriptionPlan
import com.example.feature.session.SessionState
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    session: SessionState,
    container: AppContainer,
    onRefreshAccess: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.THREE_MONTHS) }
    var paymentConfig by remember { mutableStateOf(PaymentConfig()) }
    var referenceCode by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showEsewaSection by remember { mutableStateOf(false) }

    val requests by container.subscriptionRepository.observeUserPaymentRequests(session.uid)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> screenshotUri = uri }
    )

    LaunchedEffect(Unit) {
        container.subscriptionRepository.fetchPaymentConfig().onSuccess {
            paymentConfig = it
        }
    }

    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    fun openWhatsAppForPlan(plan: SubscriptionPlan) {
        val message = buildString {
            appendLine("Hello CEE Medico Nepal Admin,")
            appendLine("I would like to activate a Premium Subscription:")
            appendLine("- Plan: ${plan.title} (${plan.durationLabel} / ${plan.durationDays} days)")
            appendLine("- Launch Offer Price: NPR ${nf.format(plan.priceNpr)}")
            appendLine("- Course: ${session.selectedModule.displayName}")
            appendLine("- Student: ${session.profile.name.ifBlank { "Student" }}")
            append("- Email: ${session.profile.email}")
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val phone = paymentConfig.whatsappNumber.filter { it.isDigit() }.ifBlank { "9779812240229" }
        val url = "https://wa.me/$phone?text=$encoded"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        } catch (_: Exception) {
            scope.launch {
                snackbar.showSnackbar("WhatsApp or browser not available. Message WhatsApp +$phone with your account email.")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Subscription & Access") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            onRefreshAccess()
                            scope.launch { snackbar.showSnackbar("Checking server subscription status...") }
                        },
                        modifier = Modifier.testTag("refresh_access_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh access status")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Current Access Status", style = MaterialTheme.typography.titleMedium)
                            AccountStatusBadge(status = session.access.status)
                        }
                        Text(session.access.statusBannerMessage, style = MaterialTheme.typography.bodyMedium)
                        if (session.access.expiresAtMillis > 0L) {
                            Text(
                                text = "Validity: ${NepalTime.formatDateTime(session.access.expiresAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onRefreshAccess()
                                scope.launch { snackbar.showSnackbar("Synced latest access state from server.") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Refresh Server Access Status")
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Launch Offer Plans", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Covers NMCLE, PGCEE, Nursing License, Mock Exams & Global Study Cards. Verified server-side upon admin activation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(SubscriptionPlan.entries) { plan ->
                val selected = plan == selectedPlan
                CeeCard(
                    onClick = { selectedPlan = plan },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_card_${plan.id}"),
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    borderColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(plan.title, style = MaterialTheme.typography.titleMedium)
                                if (plan.badge != null) {
                                    StatusPill(
                                        text = plan.badge,
                                        containerColor = CeeColors.SuccessContainer,
                                        contentColor = CeeColors.Success
                                    )
                                }
                            }
                            Text(
                                text = "Validity: ${plan.durationLabel} (${plan.durationDays} days)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (plan.originalPriceNpr != null) {
                                Text(
                                    text = "NPR ${nf.format(plan.originalPriceNpr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                            Text(
                                text = "NPR ${nf.format(plan.priceNpr)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { openWhatsAppForPlan(selectedPlan) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activate_whatsapp_button")
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Activate ${selectedPlan.title} via WhatsApp (NPR ${nf.format(selectedPlan.priceNpr)})")
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("eSewa Receipt Upload (Optional)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "eSewa ID: ${paymentConfig.esewaId} (${paymentConfig.accountName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(onClick = { showEsewaSection = !showEsewaSection }) {
                                Text(if (showEsewaSection) "Hide" else "Submit Proof")
                                Icon(
                                    imageVector = if (showEsewaSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }

                        AnimatedVisibility(visible = showEsewaSection) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(paymentConfig.instructions, style = MaterialTheme.typography.bodySmall)

                                OutlinedTextField(
                                    value = referenceCode,
                                    onValueChange = { referenceCode = it },
                                    label = { Text("eSewa Transaction Reference / Remarks") },
                                    placeholder = { Text("e.g. 0079KXYZ12") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (screenshotUri != null) {
                                            "Screenshot Selected"
                                        } else {
                                            "Select eSewa Screenshot (Photo Picker)"
                                        }
                                    )
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            isSubmitting = true
                                            val res = container.subscriptionRepository.submitPaymentRequest(
                                                uid = session.uid,
                                                email = session.profile.email,
                                                plan = selectedPlan,
                                                referenceCode = referenceCode,
                                                screenshotUri = screenshotUri
                                            )
                                            isSubmitting = false
                                            res.fold(
                                                onSuccess = {
                                                    referenceCode = ""
                                                    screenshotUri = null
                                                    snackbar.showSnackbar("Payment submitted for admin verification.")
                                                },
                                                onFailure = { err ->
                                                    snackbar.showSnackbar(err.localizedMessage ?: "Submission failed")
                                                }
                                            )
                                        }
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("submit_esewa_button")
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator()
                                    } else {
                                        Icon(Icons.Rounded.Send, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Submit ${selectedPlan.title} (NPR ${nf.format(selectedPlan.priceNpr)})")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (requests.isNotEmpty()) {
                item {
                    Text("Your Payment Requests", style = MaterialTheme.typography.titleMedium)
                }
                items(requests, key = { it.id }) { req ->
                    CeeCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${req.planName} • NPR ${nf.format(req.amountNpr)}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Ref: ${req.referenceCode.ifBlank { "Screenshot" }} • ${NepalTime.formatDateTime(req.submittedAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (req.adminNotes.isNotBlank()) {
                                    Text(req.adminNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            StatusPill(
                                text = req.status.uppercase(),
                                containerColor = when (req.status.lowercase()) {
                                    "approved" -> CeeColors.SuccessContainer
                                    "rejected" -> CeeColors.ErrorContainer
                                    else -> CeeColors.WarningContainer
                                },
                                contentColor = when (req.status.lowercase()) {
                                    "approved" -> CeeColors.Success
                                    "rejected" -> CeeColors.Error
                                    else -> CeeColors.Warning
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
