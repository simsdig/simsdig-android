package com.android.feature.profile.ui.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.components.Dimens
import com.android.feature.profile.ui.components.TopBarGeneral
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

private object LegalScreenConstants {
    val CONTAINER_PADDING = 16.dp
    val LINE_HEIGHT = 22.sp
    val TITLE_SIZE = 18.sp
    val CONTENT_SIZE = 14.sp
}

@Composable
fun LegalScreen(
    title: String,
    content: String,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopBarGeneral(
                title = title,
                onBackClick = { navController.popBackStack() }
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        LegalContent(
            title = title,
            content = content,
            modifier = modifier.padding(innerPadding)
        )
    }
}

@Composable
private fun LegalContent(
    title: String,
    content: String,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(Dimens.CONTENT_HORIZONTAL_PADDING)
            // Long-form prose, so the narrower reading measure rather than the form cap: the
            // privacy policy keeps a readable line length on a tablet instead of running the full
            // width of the window.
            .readingWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
                .background(BackgroundPaperLight)
                .padding(LegalScreenConstants.CONTAINER_PADDING)
        ) {
            Column {
                Text(
                    text = title,
                    fontSize = LegalScreenConstants.TITLE_SIZE,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = content,
                    fontSize = LegalScreenConstants.CONTENT_SIZE,
                    fontFamily = CustomFontFamily,
                    lineHeight = LegalScreenConstants.LINE_HEIGHT,
                    color = TextSecondaryLight
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.HEADER_SPACING))
    }
}

@AdaptivePreviews
@Composable
private fun LegalContentPreview() {
    CoreAppTheme(darkTheme = false) {
        LegalContent(
            title = ProfileLegalTexts.PRIVACY_TITLE,
            content = ProfileLegalTexts.PRIVACY_POLICY
        )
    }
}
