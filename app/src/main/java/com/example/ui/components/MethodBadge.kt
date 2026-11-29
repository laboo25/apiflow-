package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Dimens
import com.example.ui.theme.MethodBadgeStyle
import com.example.ui.theme.apiColors

@Composable
fun MethodBadge(method: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.apiColors.method.forMethod(method)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.methodBadgeWidth)
            .clip(RoundedCornerShape(8.dp))
            .background(style.container)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = method.uppercase(),
            style = MethodBadgeStyle,
            color = style.content,
            maxLines = 1,
        )
    }
}
