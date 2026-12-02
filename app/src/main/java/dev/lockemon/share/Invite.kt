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
