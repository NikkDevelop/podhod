package dev.nikk.podhod.data

import java.io.File

data class UpdateState(
    val checking: Boolean = false,
    val info: UpdateInfo? = null,
    val available: Boolean = false,
    val error: String? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val file: File? = null,
    val message: String? = null
)
