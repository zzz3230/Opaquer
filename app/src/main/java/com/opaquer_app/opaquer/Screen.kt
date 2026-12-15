package com.opaquer_app.opaquer

import kotlinx.serialization.Serializable

sealed interface Screen{

    @Serializable
    data object Greeting : Screen

    @Serializable
    data object ArchiveBrowser : Screen

    @Serializable
    data class ImageViewScreen (
        val filePath: String
    ) : Screen
}
