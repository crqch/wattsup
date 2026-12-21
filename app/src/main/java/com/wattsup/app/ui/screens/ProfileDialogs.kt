package com.wattsup.app.ui.screens

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.wattsup.app.data.ProfilePhotoStore
import com.wattsup.app.domain.AchievementSession
import com.wattsup.app.domain.MissedDayGap
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.CircleIconButton
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PillStyle
import com.wattsup.app.ui.components.WattsBottomSheet
import com.wattsup.app.ui.components.rememberSheetDismiss
import com.wattsup.app.ui.components.rememberSheetDismissThen
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Decodes a stored profile photo filename or just-picked URI without blocking composition. */
@Composable
internal fun rememberProfilePhotoBitmap(photo: String): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(photo, context) {
        mutableStateOf(ProfilePhotoStore.cachedBitmap(photo)?.asImageBitmap())
    }
    LaunchedEffect(photo, context) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = if (photo.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ProfilePhotoStore.decode(context, photo)?.asImageBitmap()
            }
        }
    }
    return bitmap
}

/** Circular profile picture with a clean initial-letter fallback when none is set. */
@Composable
internal fun ProfilePhotoAvatar(
    photo: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    val bitmap = rememberProfilePhotoBitmap(photo)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surfaceAlt, CircleShape)
            .border(1.dp, colors.hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Black,
                        fontSize = (size.value * 0.42f).sp,
                        lineHeight = (size.value * 0.46f).sp,
                    ),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
    }
}

/**
 * Interactive profile photo: pressing the picture itself opens the native photo picker. A camera
 * badge mirrors that action, and a small X badge removes the photo when one is set.
 */
@Composable
internal fun EditableProfilePhoto(
    photo: String,
    name: String,
    size: Dp,
    onPhotoChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    showRemove: Boolean = true,
) {
    val colors = WattsTheme.colors
    var pendingCropSource by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) pendingCropSource = uri.toString()
    }
    val pick: () -> Unit = {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val pickLabel = if (photo.isBlank()) "choose profile photo" else "change profile photo"
    pendingCropSource?.let { source ->
        ProfilePhotoCropDialog(
            source = source,
            onDismiss = { pendingCropSource = null },
            onCropped = { cropped ->
                pendingCropSource = null
                onPhotoChange(cropped)
            },
        )
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        ProfilePhotoAvatar(
            photo = photo,
            name = name,
            size = size,
            modifier = Modifier.clickable(
                role = Role.Button,
                onClickLabel = pickLabel,
                onClick = pick,
            ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(if (size >= 80.dp) 30.dp else 26.dp)
                .clip(CircleShape)
                .background(colors.volt)
                .border(2.dp, colors.surface, CircleShape)
                .clickable(role = Role.Button, onClick = pick)
                .semantics { contentDescription = pickLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = null,
                tint = colors.inkOnVolt,
                modifier = Modifier.size(15.dp),
            )
        }
        if (showRemove && photo.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.hairline, CircleShape)
                    .clickable(role = Role.Button) { onPhotoChange("") }
                    .semantics { contentDescription = "remove profile photo" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

private fun clampCropOffset(
    offset: Offset,
    zoom: Float,
    bitmapWidth: Int,
    bitmapHeight: Int,
    viewportPx: Float,
): Offset {
    if (viewportPx <= 0f || bitmapWidth <= 0 || bitmapHeight <= 0) return Offset.Zero
    val baseScale = viewportPx / min(bitmapWidth, bitmapHeight).toFloat()
    val scale = baseScale * zoom
    val maxX = ((bitmapWidth * scale - viewportPx) / 2f).coerceAtLeast(0f)
    val maxY = ((bitmapHeight * scale - viewportPx) / 2f).coerceAtLeast(0f)
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY),
    )
}

/**
 * Circular crop dialog shown after picking a profile picture. Pinch to zoom and drag to frame the
 * face, then confirm to write a square 512px JPEG for [ProfilePhotoStore.import].
 */
@Composable
internal fun ProfilePhotoCropDialog(
    source: String,
    onDismiss: () -> Unit,
    onCropped: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = WattsTheme.colors
    val scope = rememberCoroutineScope()
    var bitmap by remember(source) { mutableStateOf<Bitmap?>(null) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var zoom by remember(source) { mutableFloatStateOf(1f) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    var viewportPx by remember { mutableIntStateOf(0) }
    var saving by remember(source) { mutableStateOf(false) }
    LaunchedEffect(source) {
        val decoded = withContext(Dispatchers.IO) {
            ProfilePhotoStore.decodeForCrop(context, source)
        }
        bitmap = decoded
        image = decoded?.asImageBitmap()
    }
    val close = { if (!saving) onDismiss() }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !saving,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Compose dialogs default to a WRAP_CONTENT window height even when the content fills
        // the screen, which pushed the bottom action row past the display edge. Force the dialog
        // window to match the full screen so the safe-drawing layout has real bounds to work with.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.paper)
                .testTag("profileCropDialog")
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp),
        ) {
            // Reserve generous vertical breathing room around the centered content. Compose
            // dialog windows can sit below the status bar while still measuring full-screen
            // height, so anchoring actions to the very bottom pushes them past the display edge.
            val viewportSize = minOf(
                300.dp,
                maxWidth,
                (maxHeight - 360.dp).coerceAtLeast(120.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "close photo crop",
                    onClick = close,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "crop photo",
                    color = colors.ink,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-0.6).sp,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .size(viewportSize)
                        .onSizeChanged { viewportPx = it.width }
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .testTag("profileCropViewport"),
                    contentAlignment = Alignment.Center,
                ) {
                    val current = image
                    if (current == null) {
                        CircularProgressIndicator(
                            color = colors.ink,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp),
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(current, viewportPx) {
                                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                                        val newZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                        val center = Offset(viewportPx / 2f, viewportPx / 2f)
                                        val centroidRelative = centroid - center
                                        val zoomedOffset = offset + pan +
                                            centroidRelative * (1f - gestureZoom)
                                        offset = clampCropOffset(
                                            offset = zoomedOffset,
                                            zoom = newZoom,
                                            bitmapWidth = current.width,
                                            bitmapHeight = current.height,
                                            viewportPx = viewportPx.toFloat(),
                                        )
                                        zoom = newZoom
                                    }
                                },
                        ) {
                            val side = size.minDimension
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = side / 2f
                            val baseScale = side / min(current.width, current.height).toFloat()
                            val scale = baseScale * zoom
                            val dstWidth = current.width * scale
                            val dstHeight = current.height * scale
                            val dstLeft = center.x + offset.x - dstWidth / 2f
                            val dstTop = center.y + offset.y - dstHeight / 2f
                            val circle = Path().apply {
                                addOval(
                                    Rect(
                                        center.x - radius,
                                        center.y - radius,
                                        center.x + radius,
                                        center.y + radius,
                                    ),
                                )
                            }
                            clipPath(circle) {
                                drawImage(
                                    image = current,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(current.width, current.height),
                                    dstOffset = IntOffset(
                                        dstLeft.roundToInt(),
                                        dstTop.roundToInt(),
                                    ),
                                    dstSize = IntSize(
                                        dstWidth.roundToInt(),
                                        dstHeight.roundToInt(),
                                    ),
                                    filterQuality = FilterQuality.Medium,
                                )
                            }
                            drawCircle(
                                color = colors.volt,
                                radius = radius - 1.25.dp.toPx(),
                                center = center,
                                style = Stroke(2.5.dp.toPx()),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "pinch or drag to frame your picture",
                    color = colors.inkMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    ),
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton(
                        text = "cancel",
                        onClick = close,
                        enabled = !saving,
                        style = PillStyle.Surface,
                        height = 52.dp,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "use photo",
                        onClick = {
                            val sourceBitmap = bitmap ?: return@PillButton
                            val viewport = viewportPx
                            if (viewport <= 0 || saving) return@PillButton
                            val baseScale = viewport / min(
                                sourceBitmap.width,
                                sourceBitmap.height,
                            ).toFloat()
                            val scale = baseScale * zoom
                            val cropSide = (viewport / scale)
                                .roundToInt()
                                .coerceIn(
                                    1,
                                    min(sourceBitmap.width, sourceBitmap.height),
                                )
                            val centerX = sourceBitmap.width / 2f - offset.x / scale
                            val centerY = sourceBitmap.height / 2f - offset.y / scale
                            val left = (centerX - cropSide / 2f)
                                .roundToInt()
                                .coerceIn(0, sourceBitmap.width - cropSide)
                            val top = (centerY - cropSide / 2f)
                                .roundToInt()
                                .coerceIn(0, sourceBitmap.height - cropSide)
                            saving = true
                            scope.launch {
                                val cropped = withContext(Dispatchers.IO) {
                                    ProfilePhotoStore.exportCropToCache(
                                        context = context,
                                        source = sourceBitmap,
                                        left = left,
                                        top = top,
                                        size = cropSide,
                                    )
                                }
                                saving = false
                                if (cropped != null) onCropped(cropped) else onDismiss()
                            }
                        },
                        enabled = image != null && !saving,
                        height = 52.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    initialPhoto: String,
    onDismiss: () -> Unit,
    onSave: (name: String, photo: String) -> Unit,
) {
    val colors = WattsTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var photo by remember { mutableStateOf(initialPhoto) }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        Text(
            text = "edit profile",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditableProfilePhoto(
                photo = photo,
                name = name,
                size = 84.dp,
                onPhotoChange = { photo = it },
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                MicroLabel(text = "NAME")
                Spacer(Modifier.height(6.dp))
                ProfileNameField(
                    value = name,
                    onValueChange = { name = it.take(ProfileDefaults.MAX_NAME_LENGTH) },
                    placeholder = "your name",
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = dismissSheet,
                style = PillStyle.Surface,
                height = 52.dp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "save",
                onClick = { dismissThen { onSave(name, photo) } },
                height = 52.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun ProfileNameField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = WattsTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceAlt)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                color = colors.ink,
            ),
            cursorBrush = SolidColor(colors.ink),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.inkFaint,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                        ),
                    )
                }
                inner()
            },
        )
    }
}

@Composable
fun AchievementSessionsSheet(
    title: String,
    emoji: String,
    description: String,
    sessions: List<AchievementSession>,
    workouts: Map<String, Workout>,
    onOpenWorkout: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = WattsTheme.colors
    val rows = sessions.mapNotNull { session -> workouts[session.workoutId]?.let { session to it } }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceAlt),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = emoji, style = TextStyle(fontSize = 24.sp, lineHeight = 27.sp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.ink,
                    style = WattsType.dialogTitle.copy(fontSize = 24.sp, lineHeight = 27.sp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MicroLabel(
                text = when (rows.size) {
                    0 -> "NO SESSIONS LINKED"
                    1 -> "1 SESSION"
                    else -> "${rows.size} SESSIONS"
                },
            )
            if (rows.isNotEmpty()) {
                Text(
                    text = "${formatCount(rows.sumOf { it.second.reps })} REPS",
                    color = colors.inkMuted,
                    style = WattsType.label.copy(fontSize = 10.sp, lineHeight = 12.sp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (rows.isEmpty()) {
                Text(
                    text = "this unlock is tied to your tracking calendar rather than one workout.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                rows.forEach { (session, workout) ->
                    val setCount = workout.sets.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .clickable(role = Role.Button) {
                                dismissThen {
                                    onDismiss()
                                    onOpenWorkout(workout.id)
                                }
                            }
                            .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatSessionDate(session.date),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
                            )
                            if (session.milestone.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = session.milestone,
                                    color = colors.ink,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${workout.reps} reps · $setCount ${if (setCount == 1) "set" else "sets"} · ${formatDuration(workout.durationMs)}",
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "done",
            onClick = dismissSheet,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

private fun formatSessionDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = if (date.year == LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    return DateTimeFormatter.ofPattern(pattern, locale).format(date).lowercase(locale)
}

@Composable
fun StreakFreezeSheet(
    freezes: List<StreakFreeze>,
    gaps: List<MissedDayGap>,
    onDismiss: () -> Unit,
    onAddFreeze: (LocalDate, LocalDate, String) -> Unit,
    onRemoveFreeze: (String) -> Unit,
) {
    val colors = WattsTheme.colors
    var pendingGap by remember { mutableStateOf<MissedDayGap?>(null) }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        Text(
            text = "restore your streak",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "missed a day doesn't have to reset your progress. restore the missed day to keep your streak going — it adds no reps, and the reason stays private in your log.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            MicroLabel(text = "MISSED DAYS TO RESTORE")
            Spacer(Modifier.height(8.dp))
            if (gaps.isEmpty()) {
                Text(
                    text = "no missed days to restore. your streak is intact.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                gaps.take(12).forEach { gap ->
                    val dayLabel = if (gap.days == 1) "1 missed day" else "${gap.days} missed days"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDateRange(gap.startDate, gap.endDate),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 15.sp, lineHeight = 19.sp),
                            )
                            Text(
                                text = dayLabel,
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            text = "restore",
                            onClick = { pendingGap = gap },
                            height = 40.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 15.dp,
                                vertical = 6.dp,
                            ),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (gaps.size > 12) {
                    Text(
                        text = "+${gaps.size - 12} older gaps. restore the most recent one first.",
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            MicroLabel(text = "RESTORED DAYS · PRIVATE LOG")
            Spacer(Modifier.height(8.dp))
            if (freezes.isEmpty()) {
                Text(
                    text = "nothing restored yet.",
                    color = colors.inkMuted,
                    style = WattsType.settingSubtitle.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                )
            } else {
                freezes.forEach { freeze ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceAlt)
                            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "❄️",
                            style = TextStyle(fontSize = 16.sp, lineHeight = 19.sp),
                            modifier = Modifier.padding(top = 1.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDateRange(freeze.startDate, freeze.endDate),
                                color = colors.ink,
                                style = WattsType.settingTitle.copy(fontSize = 14.5.sp, lineHeight = 18.sp),
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = freeze.reason.ifBlank { "no reason added" },
                                color = colors.inkMuted,
                                style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                            )
                        }
                        GhostTextButton(
                            text = "remove",
                            onClick = { onRemoveFreeze(freeze.id) },
                            color = colors.danger,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            text = "done",
            onClick = dismissSheet,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }

    pendingGap?.let { gap ->
        FreezeReasonDialog(
            gap = gap,
            onDismiss = { pendingGap = null },
            onConfirm = { reason ->
                pendingGap = null
                onAddFreeze(gap.startDate, gap.endDate, reason)
            },
        )
    }
}

@Composable
private fun FreezeReasonDialog(
    gap: MissedDayGap,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = WattsTheme.colors
    var reason by remember { mutableStateOf("") }
    WattsBottomSheet(onDismissRequest = onDismiss) {
        val dismissSheet = rememberSheetDismiss(onDismiss)
        val dismissThen = rememberSheetDismissThen()
        Text(
            text = "restore these days?",
            style = WattsType.dialogTitle,
            color = colors.ink,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "${formatDateRange(gap.startDate, gap.endDate)} · ${if (gap.days == 1) "1 day" else "${gap.days} days"}. this restores your streak continuity. only you will see the reason.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
        )
        Spacer(Modifier.height(14.dp))
        ProfileNameField(
            value = reason,
            onValueChange = { reason = it.take(StreakFreezeReasonLimit) },
            placeholder = "reason (optional)",
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PillButton(
                text = "cancel",
                onClick = dismissSheet,
                style = PillStyle.Surface,
                height = 50.dp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "restore",
                onClick = { dismissThen { onConfirm(reason) } },
                height = 50.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val StreakFreezeReasonLimit = 140

internal fun formatDateRange(start: LocalDate, end: LocalDate, locale: Locale = Locale.getDefault()): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d", locale)
    val yearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
    return if (start == end) {
        yearFormatter.format(start).lowercase(locale)
    } else {
        "${formatter.format(start).lowercase(locale)} – ${formatter.format(end).lowercase(locale)}, ${end.year}"
    }
}
