# ApiClient — Compose Theme (Dark)

## ফাইল কোথায় বসবে (package: `com.example.apiclient` বদলে নিন)
```
app/src/main/java/com/example/apiclient/ui/theme/
    Color.kt  ExtendedColors.kt  Type.kt  Shape.kt  Dimens.kt  Theme.kt
app/src/main/java/com/example/apiclient/ui/components/
    MethodBadge.kt
app/src/main/res/values/
    themes.xml  colors.xml
app/src/main/res/font/            <- নিচের ফন্টগুলো
```

## ফন্ট (Google Fonts থেকে ডাউনলোড করে `res/font/` এ রাখুন, নাম ছোট হাতের)
- Space Grotesk: `space_grotesk_medium.ttf`, `space_grotesk_semibold.ttf`, `space_grotesk_bold.ttf`
- JetBrains Mono: `jetbrains_mono_regular.ttf`, `jetbrains_mono_medium.ttf`, `jetbrains_mono_bold.ttf`

## Gradle (app/build.gradle.kts)
```kotlin
dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.material3:material3")   // 1.3+ (surfaceContainer* এর জন্য)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.9.3")
}
```

## AndroidManifest
`<application android:theme="@style/Theme.ApiClient" ...>`

## MainActivity
```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { ApiClientTheme { /* AppNavHost() */ } }
    }
}
```

## ব্যবহার
```kotlin
MethodBadge("POST")
val c = MaterialTheme.apiColors
Text("201", style = StatusCodeStyle, color = c.status.forCode(201))
Text(url, style = UrlTextStyle)
Text("RECENT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
```
Card = `Surface`/`Card` + `shape = MaterialTheme.shapes.large` + `BorderStroke(1.dp, MaterialTheme.colorScheme.outline)`।
Primary button = `Button(modifier = Modifier.height(Dimens.buttonHeight), shape = MaterialTheme.shapes.medium)`।

## Windows পরে
রঙ/ফন্ট/স্পেসিং টোকেনগুলো `Color.kt` ও `Dimens.kt` এ আলাদা আছে, তাই Compose Multiplatform এ নিলে প্রায় সরাসরি ব্যবহার করা যাবে।
