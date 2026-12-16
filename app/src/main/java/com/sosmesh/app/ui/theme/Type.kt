package com.sosmesh.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sosmesh.app.R

// The fonts are bundled inside the app (res/font), never downloaded: the app must look right offline.
// Each file is a "variable font": ONE file that can draw any weight; we ask for the weights we need.
@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weight: FontWeight) =
    Font(resId, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Overpass = FontFamily( // headlines
    variable(R.font.overpass, FontWeight.Bold),
    variable(R.font.overpass, FontWeight.ExtraBold),
)

private val SourceSans = FontFamily( // everything else
    variable(R.font.source_sans3, FontWeight.Normal),
    variable(R.font.source_sans3, FontWeight.SemiBold),
    variable(R.font.source_sans3, FontWeight.Bold),
)

private fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int) =
    TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

// Sizes follow the design. "sp" (not dp) so the text grows if the user chose large fonts.
val SosTypography = Typography(
    displaySmall = style(Overpass, FontWeight.Bold, 32, 38),
    headlineSmall = style(Overpass, FontWeight.Bold, 22, 28),
    titleLarge = style(SourceSans, FontWeight.SemiBold, 20, 26),
    titleMedium = style(SourceSans, FontWeight.SemiBold, 18, 24),
    bodyLarge = style(SourceSans, FontWeight.Normal, 18, 26),
    bodyMedium = style(SourceSans, FontWeight.Normal, 16, 24),
    labelLarge = style(SourceSans, FontWeight.SemiBold, 16, 20),
    labelMedium = style(SourceSans, FontWeight.SemiBold, 14, 18),
)
