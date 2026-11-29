package com.example.core.model

enum class MainTab(val route: String) {
    HOME("home"),
    REQUEST("request"),
    RESPONSE("response"),
    ENVS("envs"),
}

sealed interface AppScreen {
    data class Tab(val tab: MainTab) : AppScreen
    data class CollectionDetail(val collectionId: Long) : AppScreen
}
