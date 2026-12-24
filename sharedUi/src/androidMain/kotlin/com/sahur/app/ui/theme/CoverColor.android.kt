package com.sahur.app.ui.theme

import coil3.request.ImageRequest
import coil3.request.allowHardware

actual fun ImageRequest.Builder.Readable(): ImageRequest.Builder = allowHardware(false)
