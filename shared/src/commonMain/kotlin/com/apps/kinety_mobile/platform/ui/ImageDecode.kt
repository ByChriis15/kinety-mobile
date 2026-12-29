package com.apps.kinety_mobile.platform.ui

import androidx.compose.ui.graphics.ImageBitmap

/** Decodifica bytes de imagen (PNG/JPEG/WebP) a [ImageBitmap] de forma multiplataforma. */
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
