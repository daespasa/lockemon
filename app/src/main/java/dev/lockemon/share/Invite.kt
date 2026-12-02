package dev.lockemon.share

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

fun inviteLink(code: String) = "https://lockemon.es/s/$code"

fun inviteText(room: String, code: String) = "¡Únete a mi locke «$room» en Lockemon! Código: $code ${inviteLink(code)}"

/** QR de un módulo por celda (tamaño 0 = el mínimo), corrección M y margen blanco de 4 módulos. */
fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
    mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4))

/** Menú de compartir del sistema con la invitación; NEW_TASK porque se lanza desde el contexto de la aplicación. */
fun shareIntent(room: String, code: String): android.content.Intent =
    android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, inviteText(room, code)), "Invitar a $room")
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
