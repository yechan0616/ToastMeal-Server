package app.yechan.meal.domain.tray.dto

data class TrayImageResponse(
    val model: String,
    val imageUrl: String,
)

class GeneratedImage(
    val bytes: ByteArray,
    val mimeType: String?,
    val text: String?,
)
