package com.example.gmhsupport

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

fun gerarQrCode(conteudo: String, tamanho: Int = 600): Bitmap? = try {
    val matriz = QRCodeWriter().encode(
        conteudo, BarcodeFormat.QR_CODE, tamanho, tamanho, mapOf(EncodeHintType.MARGIN to 1)
    )
    val pixels = IntArray(tamanho * tamanho) { i ->
        if (matriz.get(i % tamanho, i / tamanho)) Color.BLACK else Color.WHITE
    }
    Bitmap.createBitmap(pixels, tamanho, tamanho, Bitmap.Config.RGB_565)
} catch (e: Exception) {
    null
}
