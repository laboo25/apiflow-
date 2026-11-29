package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class MethodStyle(val container: Color, val content: Color)

@Immutable
data class HttpMethodColors(
    val get: MethodStyle,
    val post: MethodStyle,
    val put: MethodStyle,
    val patch: MethodStyle,
    val delete: MethodStyle,
    val other: MethodStyle,
) {
    fun forMethod(method: String): MethodStyle = when (method.uppercase()) {
        "GET" -> get
        "POST" -> post
        "PUT" -> put
        "PATCH" -> patch
        "DELETE", "DEL" -> delete
        else -> other
    }
}

@Immutable
data class SyntaxColors(
    val key: Color,
    val string: Color,
    val number: Color,
    val keyword: Color,
    val lineNumber: Color,
    val background: Color,
    val punctuation: Color,
)

@Immutable
data class StatusColors(val success: Color, val warning: Color, val error: Color) {
    /** 2xx-3xx -> success, 4xx -> warning, 5xx/other -> error */
    fun forCode(code: Int): Color = when (code) {
        in 200..399 -> success
        in 400..499 -> warning
        else -> error
    }
}

@Immutable
data class ApiClientColors(
    val method: HttpMethodColors,
    val syntax: SyntaxColors,
    val status: StatusColors,
)

val DarkApiClientColors = ApiClientColors(
    method = HttpMethodColors(
        get = MethodStyle(GetContainer, GetContent),
        post = MethodStyle(PostContainer, PostContent),
        put = MethodStyle(PutContainer, PutContent),
        patch = MethodStyle(PatchContainer, PatchContent),
        delete = MethodStyle(DeleteContainer, DeleteContent),
        other = MethodStyle(SurfaceHighest, TextMuted),
    ),
    syntax = SyntaxColors(
        key = SyntaxKey,
        string = SyntaxString,
        number = SyntaxNumber,
        keyword = SyntaxKeyword,
        lineNumber = TextFaint,
        background = SurfaceLow,
        punctuation = TextMuted,
    ),
    status = StatusColors(Success, Warning, Danger),
)

val LightApiClientColors = ApiClientColors(
    method = HttpMethodColors(
        get = MethodStyle(LightGetContainer, LightGetContent),
        post = MethodStyle(LightPostContainer, LightPostContent),
        put = MethodStyle(LightPutContainer, LightPutContent),
        patch = MethodStyle(LightPatchContainer, LightPatchContent),
        delete = MethodStyle(LightDeleteContainer, LightDeleteContent),
        other = MethodStyle(LightSurfaceHighest, LightTextMuted),
    ),
    syntax = SyntaxColors(
        key = LightSyntaxKey,
        string = LightSyntaxString,
        number = LightSyntaxNumber,
        keyword = LightSyntaxKeyword,
        lineNumber = LightTextFaint,
        background = LightSurfaceLow,
        punctuation = LightTextMuted,
    ),
    status = StatusColors(LightSuccess, LightWarning, LightDanger),
)

val LocalApiClientColors = staticCompositionLocalOf { DarkApiClientColors }

/** Usage: MaterialTheme.apiColors.method.forMethod("POST") */
val MaterialTheme.apiColors: ApiClientColors
    @Composable
    @ReadOnlyComposable
    get() = LocalApiClientColors.current
