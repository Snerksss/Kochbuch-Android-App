package com.snerksss.kochbuch.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.snerksss.kochbuch.data.RecipeStepIngredientDto
import com.snerksss.kochbuch.util.formatAmount

@Composable
fun StepTextView(
    instruction: String,
    stepIngredients: List<RecipeStepIngredientDto>,
    scaleFactor: Double,
    large: Boolean = false
) {
    val byKey = stepIngredients.associateBy { it.placeholderKey }
    val regex = Regex("\\{\\{([^}]+)\\}\\}")
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

    val annotated = buildAnnotatedString {
        var lastIdx = 0
        for (match in regex.findAll(instruction)) {
            if (match.range.first > lastIdx) {
                append(instruction.substring(lastIdx, match.range.first))
            }
            val key = match.groupValues[1]
            val ing = byKey[key]
            if (ing != null) {
                val scaled = formatAmount(ing.resolvedAmount * scaleFactor)
                withStyle(
                    SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(" $scaled ${ing.unit} ${ing.ingredientName} ")
                }
            } else {
                append(match.value)
            }
            lastIdx = match.range.last + 1
        }
        if (lastIdx < instruction.length) {
            append(instruction.substring(lastIdx))
        }
    }

    Text(
        text = annotated,
        style = if (large) {
            MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 30.sp)
        } else {
            MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
        }
    )
}
