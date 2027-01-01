package com.example.feature.subscription

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    session: SessionState,
    container: AppContainer,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var selectedPlan by remember { mutableStateOf(SubscriptionPlan.THREE_MONTHS) }
    var paymentConfig by remember { mutableStateOf(PaymentConfig()) }
    var referenceCode by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Premium Subscription") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Current Access", style = MaterialTheme.typography.titleMedium)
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
                    }
                }
            }

            item {
                Text("Launch Offer Plans", style = MaterialTheme.typography.titleMedium)
            }

            items(SubscriptionPlan.entries) { plan ->
                val selected = plan == selectedPlan
                CeeCard(
                    onClick = { selectedPlan = plan },
                    modifier = Modifier.fillMaxWidth(),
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            Text("Validity: ${plan.durationLabel} (${plan.durationDays} days)", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            text = "NPR ${plan.priceNpr}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("eSewa Payment Submission", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "eSewa ID: ${paymentConfig.esewaId} (${paymentConfig.accountName})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                                Text("Submit ${selectedPlan.title} (NPR ${selectedPlan.priceNpr})")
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
                                Text("${req.planName} • NPR ${req.amountNpr}", style = MaterialTheme.typography.titleSmall)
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
