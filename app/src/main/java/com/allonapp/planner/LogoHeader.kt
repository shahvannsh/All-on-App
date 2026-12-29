package com.allonapp.planner

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * Logo lockup that swaps between the light and dark variant depending on the
 * app's own theme setting (not just the system setting), so it always
 * matches whatever the user picked with the theme toggle.
 *
 * Only sets the source image's real aspect ratio (1200x800) - width/size is
 * entirely up to the caller's modifier (e.g. fillMaxWidth(), fillMaxWidth(0.6f),
 * a fixed width), so it scales correctly wherever it's placed instead of being
 * silently capped by a size baked into this composable.
 */
@Composable
fun LogoHeader(mode: ThemeMode, modifier: Modifier = Modifier) {
    val dark = isDarkTheme(mode)
    Image(
        painter = painterResource(if (dark) R.drawable.logo_dark else R.drawable.logo_light),
        contentDescription = "All on App",
        modifier = modifier.aspectRatio(1200f / 800f),
        contentScale = ContentScale.Fit
    )
}
