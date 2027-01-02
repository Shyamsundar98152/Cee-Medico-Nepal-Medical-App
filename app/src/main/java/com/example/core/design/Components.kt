package com.example.core.design

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.core.common.StudyUrlUtils
import com.example.core.network.ConnectivityMonitor
import com.example.domain.model.AccountStatus
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyImage
import kotlinx.coroutines.delay

@Composable
fun CeeCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.medium
    val border = BorderStroke(1.dp, borderColor)
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            border = border,
            elevation = elevation,
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AccountStatusBadge(status: AccountStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        AccountStatus.PREMIUM -> CeeColors.SuccessContainer to CeeColors.Success
        AccountStatus.DEMO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        AccountStatus.PENDING -> CeeColors.WarningContainer to CeeColors.Warning
        AccountStatus.BLOCKED, AccountStatus.EXPIRED -> CeeColors.ErrorContainer to CeeColors.Error
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun OfflineBanner(
    isOnline: Boolean,
    lastSyncedLabel: String,
    onSyncClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (isOnline) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CeeColors.WarningContainer,
        contentColor = Color(0xFF78350F),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = "Offline mode",
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Offline mode — cached data active",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Last synced: $lastSyncedLabel",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (onSyncClick != null) {
                IconButton(onClick = onSyncClick) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry sync",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ModuleSelectorChips(
    selectedModule: ExamModule,
    onSelectModule: (ExamModule) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ExamModule.entries.forEach { module ->
            val selected = module == selectedModule
            Surface(
                onClick = { onSelectModule(module) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("module_chip_${module.id}"),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    }
                )
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        text = module.shortName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CeeLoadingState(
    message: String = "Loading from CEE Medico Nepal...",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun CeeEmptyState(
    title: String,
    message: String,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CeeCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(4.dp))
                    Button(onClick = onAction) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
fun CeeErrorState(
    title: String = "Unable to load data",
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CeeCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (onRetry != null) {
                    OutlinedButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Try Again")
                    }
                }
            }
        }
    }
}

val LocalIsOnline = compositionLocalOf { true }

fun preloadImageUrls(context: android.content.Context, urls: List<String>) {
    if (urls.isEmpty()) return
    val loader = context.imageLoader
    urls.asSequence()
        .flatMap { StudyUrlUtils.buildImageCandidates(it).take(1).asSequence() }
        .distinct()
        .forEach { resolved ->
            val request = ImageRequest.Builder(context)
                .data(resolved)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .build()
            loader.enqueue(request)
        }
}

@Composable
fun MedicalAsyncImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    fallbackUrl: String = ""
) {
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val candidates = remember(url, fallbackUrl) {
        StudyUrlUtils.buildImageCandidates(url, fallbackUrl)
    }

    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var retryAttempt by remember(candidates) { mutableIntStateOf(0) }
    var autoRetryCount by remember(candidates) { mutableIntStateOf(0) }
    var isFailed by remember(candidates) { mutableStateOf(false) }

    LaunchedEffect(isOnline, candidates) {
        if (isOnline && isFailed && candidates.isNotEmpty()) {
            isFailed = false
            candidateIndex = 0
            autoRetryCount = 0
            retryAttempt++
        }
    }

    LaunchedEffect(isOnline, isFailed, autoRetryCount, candidates) {
        if (isOnline && isFailed && autoRetryCount < 2 && candidates.isNotEmpty()) {
            delay(if (autoRetryCount == 0) 450L else 1500L)
            isFailed = false
            candidateIndex = 0
            autoRetryCount++
            retryAttempt++
        }
    }

    val activeUrl = candidates.getOrNull(candidateIndex).orEmpty()
    if (activeUrl.isBlank()) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = "No valid image link",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        return
    }

    val activeData: Any? = remember(activeUrl) {
        if (StudyUrlUtils.isDataImageUri(activeUrl)) {
            StudyUrlUtils.decodeDataImageUri(activeUrl)
        } else {
            activeUrl
        }
    }

    val imageRequest = remember(activeData, retryAttempt) {
        ImageRequest.Builder(context)
            .data(activeData)
            .crossfade(true)
            .memoryCachePolicy(if (retryAttempt > 0) CachePolicy.WRITE_ONLY else CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .setParameter("retry", retryAttempt, memoryCacheKey = null)
            .build()
    }

    SubcomposeAsyncImage(
        model = imageRequest,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        onSuccess = {
            isFailed = false
            autoRetryCount = 0
        },
        onError = { errorState ->
            android.util.Log.w(
                "MedicalAsyncImage",
                "Failed loading [$activeUrl] (${candidateIndex + 1}/${candidates.size}): ${errorState.result.throwable.message}"
            )
            if (candidateIndex + 1 < candidates.size) {
                candidateIndex++
            } else {
                isFailed = true
            }
        },
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
        },
        error = {
            val stillRetrying = (candidateIndex + 1 < candidates.size) || (isOnline && autoRetryCount < 2)
            if (stillRetrying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            } else {
                val onlineNow = remember(isOnline, retryAttempt) {
                    isOnline || ConnectivityMonitor(context).isCurrentlyOnline()
                }
                val triggerManualRetry: () -> Unit = {
                    isFailed = false
                    candidateIndex = 0
                    autoRetryCount = 0
                    retryAttempt++
                }
                val browserUrl = remember(url, activeUrl) {
                    val normalized = StudyUrlUtils.normalizeImageUrl(url).ifBlank { activeUrl }
                    if (normalized.startsWith("https://", true) || normalized.startsWith("http://", true)) {
                        normalized
                    } else {
                        ""
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = triggerManualRetry)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (onlineNow) Icons.Rounded.BrokenImage else Icons.Rounded.CloudOff,
                            contentDescription = if (onlineNow) "Could not load image" else "Waiting for connection",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = if (onlineNow) {
                                "Could not load image"
                            } else {
                                "Offline — loads automatically when online"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = triggerManualRetry) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", style = MaterialTheme.typography.labelMedium)
                            }
                            if (browserUrl.isNotBlank()) {
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(browserUrl))
                                        )
                                    }
                                }) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun ZoomableImageDialog(
    image: StudyImage,
    onDismiss: () -> Unit
) {
    SwipeableImageGalleryDialog(
        images = listOf(image),
        initialIndex = 0,
        onDismiss = onDismiss
    )
}

@Composable
fun SwipeableImageGalleryDialog(
    images: List<StudyImage>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, images.lastIndex),
        pageCount = { images.size }
    )
    val currentImage = images[pagerState.currentPage]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF020617)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val img = images[page]
                    var scale by remember(page) { mutableFloatStateOf(1f) }
                    var offset by remember(page) { mutableStateOf(Offset.Zero) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    offset = if (nextScale > 1f) offset + pan else Offset.Zero
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        MedicalAsyncImage(
                            url = img.url,
                            fallbackUrl = img.fallbackUrl,
                            contentDescription = img.alt.ifBlank { img.caption.ifBlank { "Clinical diagram" } },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                ),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (images.size > 1) {
                        Surface(
                            color = Color(0xAA0F172A),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${images.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close viewer",
                            tint = Color.White
                        )
                    }
                }

                if (currentImage.caption.isNotBlank() || currentImage.attribution.isNotBlank() ||
                    currentImage.category.isNotBlank() || currentImage.sourcePage.isNotBlank()
                ) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        color = Color(0xCC0F172A)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (currentImage.category.isNotBlank()) {
                                Text(
                                    text = currentImage.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CeeColors.AccentBlue
                                )
                            }
                            if (currentImage.caption.isNotBlank()) {
                                Text(
                                    text = currentImage.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                            if (currentImage.attribution.isNotBlank()) {
                                Text(
                                    text = "Source: ${currentImage.attribution}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (currentImage.url.isNotBlank()) {
                                    OutlinedButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentImage.url)))
                                        }
                                    }) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Image")
                                    }
                                }
                                if (currentImage.sourcePage.isNotBlank()) {
                                    OutlinedButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentImage.sourcePage)))
                                        }
                                    }) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Reference")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
