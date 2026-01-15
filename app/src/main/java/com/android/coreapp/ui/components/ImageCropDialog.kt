package com.android.coreapp.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.coreapp.R
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import kotlin.math.max
import kotlin.math.min

@Composable
fun ImageCropDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onCropComplete: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 1f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Batal",
                            fontSize = 16.sp,
                            fontFamily = CustomFontFamily,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "Sesuaikan Foto",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CustomFontFamily,
                        color = Color.White
                    )
                    TextButton(
                        onClick = {
                            val croppedBitmap = cropBitmap(
                                bitmap = bitmap,
                                scale = scale,
                                offsetX = offsetX,
                                offsetY = offsetY,
                                containerSize = containerSize
                            )
                            onCropComplete(croppedBitmap)
                        }
                    ) {
                        Text(
                            text = "Selesai",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CustomFontFamily,
                            color = Primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Image with crop overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1A1A1A))
                            .onSizeChanged { containerSize = it }
                    ) {
                        // Image layer
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Crop Preview",
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        scale = (scale * zoom).coerceIn(1f, 4f)

                                        val maxOffsetX = (containerSize.width * (scale - 1)) / 2
                                        val maxOffsetY = (containerSize.height * (scale - 1)) / 2

                                        offsetX = (offsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                        offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                },
                            contentScale = ContentScale.Crop
                        )

                        // Overlay with transparent circle using drawWithContent
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val canvasWidth = size.width
                                    val canvasHeight = size.height
                                    val centerX = canvasWidth / 2
                                    val centerY = canvasHeight / 2
                                    val radius = min(canvasWidth, canvasHeight) / 2 * 0.88f

                                    // Create circle path
                                    val circlePath = Path().apply {
                                        addOval(
                                            Rect(
                                                left = centerX - radius,
                                                top = centerY - radius,
                                                right = centerX + radius,
                                                bottom = centerY + radius
                                            )
                                        )
                                    }

                                    // Draw dark overlay outside the circle
                                    clipPath(circlePath, clipOp = ClipOp.Difference) {
                                        drawRect(
                                            color = Color.Black.copy(alpha = 0.7f),
                                            size = Size(canvasWidth, canvasHeight)
                                        )
                                    }

                                    // Draw circle border with glow effect
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.15f),
                                        radius = radius + 4f,
                                        center = Offset(centerX, centerY),
                                        style = Stroke(width = 8f)
                                    )

                                    drawCircle(
                                        color = Color.White,
                                        radius = radius,
                                        center = Offset(centerX, centerY),
                                        style = Stroke(width = 2.5f)
                                    )

                                    // Draw corner indicators for better UX
                                    val indicatorLength = 24f
                                    val indicatorOffset = radius * 0.707f // cos(45°)

                                    // Top-left
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX - indicatorOffset, centerY - indicatorOffset - indicatorLength / 2),
                                        end = Offset(centerX - indicatorOffset, centerY - indicatorOffset + indicatorLength / 2),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX - indicatorOffset - indicatorLength / 2, centerY - indicatorOffset),
                                        end = Offset(centerX - indicatorOffset + indicatorLength / 2, centerY - indicatorOffset),
                                        strokeWidth = 3f
                                    )

                                    // Top-right
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX + indicatorOffset, centerY - indicatorOffset - indicatorLength / 2),
                                        end = Offset(centerX + indicatorOffset, centerY - indicatorOffset + indicatorLength / 2),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX + indicatorOffset - indicatorLength / 2, centerY - indicatorOffset),
                                        end = Offset(centerX + indicatorOffset + indicatorLength / 2, centerY - indicatorOffset),
                                        strokeWidth = 3f
                                    )

                                    // Bottom-left
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX - indicatorOffset, centerY + indicatorOffset - indicatorLength / 2),
                                        end = Offset(centerX - indicatorOffset, centerY + indicatorOffset + indicatorLength / 2),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX - indicatorOffset - indicatorLength / 2, centerY + indicatorOffset),
                                        end = Offset(centerX - indicatorOffset + indicatorLength / 2, centerY + indicatorOffset),
                                        strokeWidth = 3f
                                    )

                                    // Bottom-right
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX + indicatorOffset, centerY + indicatorOffset - indicatorLength / 2),
                                        end = Offset(centerX + indicatorOffset, centerY + indicatorOffset + indicatorLength / 2),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(centerX + indicatorOffset - indicatorLength / 2, centerY + indicatorOffset),
                                        end = Offset(centerX + indicatorOffset + indicatorLength / 2, centerY + indicatorOffset),
                                        strokeWidth = 3f
                                    )
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundPaperLight)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            scale = (scale - 0.2f).coerceAtLeast(1f)
                        },
                        enabled = scale > 1f
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_remove_24),
                            contentDescription = "Zoom Out",
                            tint = if (scale > 1f) Primary else TextSecondaryLight,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Text(
                        text = "${(scale * 100).toInt()}%",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )

                    // Zoom in
                    IconButton(
                        onClick = {
                            scale = (scale + 0.2f).coerceAtMost(4f)
                        },
                        enabled = scale < 4f
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_add_24),
                            contentDescription = "Zoom In",
                            tint = if (scale < 4f) Primary else TextSecondaryLight,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    TextButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh_24),
                            contentDescription = "Reset",
                            tint = Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily,
                            color = Primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Pinch untuk zoom, geser untuk mengatur posisi",
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = TextSecondaryLight,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

private fun cropBitmap(
    bitmap: Bitmap,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    containerSize: IntSize
): Bitmap {
    if (containerSize.width == 0 || containerSize.height == 0) return bitmap

    val canvasWidth = containerSize.width.toFloat()
    val canvasHeight = containerSize.height.toFloat()

    val scaleFactor = max(
        canvasWidth / bitmap.width,
        canvasHeight / bitmap.height
    )

    val scaledWidth = bitmap.width * scaleFactor * scale
    val scaledHeight = bitmap.height * scaleFactor * scale

    // Calculate image position
    val left = (canvasWidth - scaledWidth) / 2 + offsetX
    val top = (canvasHeight - scaledHeight) / 2 + offsetY

    // Calculate crop circle
    val centerX = canvasWidth / 2
    val centerY = canvasHeight / 2
    val radius = min(canvasWidth, canvasHeight) / 2 * 0.88f

    // Map crop circle to original bitmap coordinates
    val cropLeft = (centerX - radius - left) / (scaleFactor * scale)
    val cropTop = (centerY - radius - top) / (scaleFactor * scale)
    val cropSize = (radius * 2) / (scaleFactor * scale)

    // Ensure crop area is within bitmap bounds
    val actualLeft = cropLeft.coerceIn(0f, bitmap.width.toFloat())
    val actualTop = cropTop.coerceIn(0f, bitmap.height.toFloat())
    val actualRight = (cropLeft + cropSize).coerceIn(0f, bitmap.width.toFloat())
    val actualBottom = (cropTop + cropSize).coerceIn(0f, bitmap.height.toFloat())

    val actualWidth = (actualRight - actualLeft).toInt()
    val actualHeight = (actualBottom - actualTop).toInt()

    if (actualWidth <= 0 || actualHeight <= 0) return bitmap

    // Crop the bitmap
    val croppedBitmap = Bitmap.createBitmap(
        bitmap,
        actualLeft.toInt(),
        actualTop.toInt(),
        actualWidth,
        actualHeight
    )

    // Create a square bitmap with the cropped content
    val size = min(actualWidth, actualHeight)
    val squareBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(squareBitmap)

    val srcRect = android.graphics.Rect(0, 0, actualWidth, actualHeight)
    val dstRect = android.graphics.Rect(0, 0, size, size)

    canvas.drawBitmap(croppedBitmap, srcRect, dstRect, null)

    croppedBitmap.recycle()

    return squareBitmap
}

