package com.android.feature.profile.ui.edit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.android.core.designsystem.components.toast.ErrorToast
import com.android.core.designsystem.components.toast.SuccessToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun EditProfileScreen(
    navController: NavController,
    viewModel: EditProfileViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isToastError by remember { mutableStateOf(false) }

    LaunchedEffect(key1 = true) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is EditProfileEffect.ShowToast -> {
                    toastMessage = effect.message
                    isToastError = effect.isError
                }
                is EditProfileEffect.NavigateBack -> {
                    navController.popBackStack()
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2000)
            toastMessage = null
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            // Modern phone cameras shoot 12-48MP photos; decoding one at full resolution (an
            // avatar never needs more than ~1024px) allocates tens of MB and can take seconds, and
            // was previously done synchronously on the main thread (this callback ran inline,
            // un-dispatched), freezing the UI right after picking a photo. Downsample via
            // inSampleSize and decode on Dispatchers.IO instead.
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val mimeType = context.contentResolver.getType(uri)
                    val allowedMimeTypes = listOf("image/jpeg", "image/jpg", "image/png", "image/webp")

                    if (mimeType !in allowedMimeTypes) {
                        return@launch
                    }

                    val filename = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        cursor.moveToFirst()
                        cursor.getString(nameIndex)
                    } ?: "profile_image_${System.currentTimeMillis()}.jpg"

                    val downsampledBitmap = decodeDownsampledBitmap(context, uri, maxDimensionPx = 1024)

                    if (downsampledBitmap != null) {
                        viewModel.imageReadyForCrop(downsampledBitmap, filename)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    val actions = remember(viewModel) {
        EditProfileActions(
            onRefresh = viewModel::refresh,
            onRetry = viewModel::retry,
            onSelectField = viewModel::selectField,
            onUpdateFieldValue = viewModel::updateFieldValue,
            onSaveField = viewModel::saveField,
            onSaveAllChanges = viewModel::saveAllChanges,
            onDiscardAllChanges = viewModel::discardAllChanges,
            onDismissSheet = viewModel::dismissSheet,
            onShowDatePicker = viewModel::showDatePicker,
            onClearActiveField = viewModel::clearActiveField,
            onToggleGuardian = viewModel::toggleGuardian,
            onSearchLocation = viewModel::searchLocation,
            onSelectLocation = viewModel::selectLocation,
            onOpenLocationPicker = viewModel::openLocationPicker,
            onClearLocation = viewModel::clearLocation,
            onDismissLocationPicker = viewModel::dismissLocationPicker,
            onRetryLocationLoad = viewModel::retryLocationLoad,
            onSearchCountry = viewModel::searchCountry,
            onSelectCountry = viewModel::selectCountry,
            onDismissCountryPicker = viewModel::dismissCountryPicker,
            onRetryCountriesLoad = viewModel::retryCountriesLoad,
            onDismissCropDialog = viewModel::dismissCropDialog,
            onImageCropped = viewModel::imageCropped,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        EditProfileContent(
            uiState = uiState,
            actions = actions,
            onBackClick = { navController.popBackStack() },
            onPickImageClick = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = modifier
        )

        SuccessToast(
            visible = toastMessage != null && !isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp)
        )

        ErrorToast(
            visible = toastMessage != null && isToastError,
            message = toastMessage ?: "",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp)
        )
    }
}

/**
 * Decodes [uri] downsampled to roughly [maxDimensionPx] on its longer side, instead of at the
 * source's full resolution (a profile avatar never needs more than that). Uses a bounds-only pass
 * to size [BitmapFactory.Options.inSampleSize] before the real decode, per the standard Android
 * "Loading Large Bitmaps Efficiently" recipe.
 */
private fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }

    var sampleSize = 1
    if (bounds.outHeight > maxDimensionPx || bounds.outWidth > maxDimensionPx) {
        val halfHeight = bounds.outHeight / 2
        val halfWidth = bounds.outWidth / 2
        while (halfHeight / sampleSize >= maxDimensionPx && halfWidth / sampleSize >= maxDimensionPx) {
            sampleSize *= 2
        }
    }

    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }
}
