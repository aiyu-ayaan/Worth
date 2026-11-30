package com.aiyu.worth.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle

// MD3 baseline type scale (system Roboto Flex) including the Expressive emphasized roles.
val Typography = Typography()

/** Tabular figures so amounts do not jump while digits change or count up (04-DESIGN-SYSTEM.md §3). */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
