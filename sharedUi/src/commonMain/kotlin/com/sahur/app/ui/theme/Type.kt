package com.sahur.app.ui.theme

import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sahur.app.ui.resources.Res
import com.sahur.app.ui.resources.sofia_sans_bold
import com.sahur.app.ui.resources.sofia_sans_extrabold
import com.sahur.app.ui.resources.sofia_sans_medium
import com.sahur.app.ui.resources.sofia_sans_regular
import org.jetbrains.compose.resources.Font

@Composable
fun AppFamily(): FontFamily = FontFamily(
        Font(Res.font.sofia_sans_regular, FontWeight.Normal),
        Font(Res.font.sofia_sans_medium, FontWeight.Medium),
        Font(Res.font.sofia_sans_bold, FontWeight.Bold),
        Font(Res.font.sofia_sans_extrabold, FontWeight.ExtraBold),
)

fun appTypography(family: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        displayMedium = base.displayMedium.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        displaySmall = base.displaySmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        headlineLarge = base.headlineLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        headlineMedium = base.headlineMedium.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        headlineSmall = base.headlineSmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.ExtraBold),
        titleLarge = base.titleLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.Bold),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em),
        bodyMedium = base.bodyMedium.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em),
        bodySmall = base.bodySmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em),
        labelLarge = base.labelLarge.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em, fontWeight = FontWeight.Bold),
        labelMedium = base.labelMedium.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em),
        labelSmall = base.labelSmall.copy(fontFamily = family, letterSpacing = 0.sp, lineHeight = 1.35.em),
    )
}
