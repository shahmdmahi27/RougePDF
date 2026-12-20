package com.shahmdmahi.rougepdf.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe Navigation Compose routes for RougePDF. */
sealed interface RougeRoute {
    @Serializable
    data object Home : RougeRoute

    @Serializable
    data object Recents : RougeRoute

    @Serializable
    data object Settings : RougeRoute

    @Serializable
    data class Viewer(val uriString: String? = null) : RougeRoute

    @Serializable
    data object Merge : RougeRoute

    @Serializable
    data object Split : RougeRoute

    @Serializable
    data object Organize : RougeRoute

    @Serializable
    data object ImageToPdf : RougeRoute

    @Serializable
    data object PdfToImages : RougeRoute

    @Serializable
    data object Compress : RougeRoute

    @Serializable
    data object Protect : RougeRoute

    @Serializable
    data object Unlock : RougeRoute

    @Serializable
    data object Watermark : RougeRoute

    @Serializable
    data object PageNumbers : RougeRoute

    @Serializable
    data object Sign : RougeRoute

    @Serializable
    data object ExtractText : RougeRoute

    @Serializable
    data object ScanToPdf : RougeRoute

    @Serializable
    data object EditMetadata : RougeRoute

    @Serializable
    data object Result : RougeRoute

    @Serializable
    data object ShareAction : RougeRoute

    @Serializable
    data object Licenses : RougeRoute

    @Serializable
    data object PrivacyPolicy : RougeRoute
}
