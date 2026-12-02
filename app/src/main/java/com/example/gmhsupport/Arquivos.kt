package com.example.gmhsupport

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale

const val TAMANHO_MAXIMO_CERTIDAO = 5L * 1024 * 1024
val TIPOS_CERTIDAO = arrayOf("application/pdf", "image/jpeg", "image/png")

class ArquivoEscolhido(val nome: String, val tipo: String, val bytes: ByteArray)

fun Context.lerCertidao(uri: Uri): Result<ArquivoEscolhido> {
    var nome = "certidao"
    var tamanho = -1L
    contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val iNome = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val iTamanho = c.getColumnIndex(OpenableColumns.SIZE)
            if (iNome >= 0) nome = c.getString(iNome) ?: nome
            if (iTamanho >= 0 && !c.isNull(iTamanho)) tamanho = c.getLong(iTamanho)
        }
    }
    if (tamanho > TAMANHO_MAXIMO_CERTIDAO) {
        return Result.failure(IllegalArgumentException("O arquivo tem ${tamanhoTexto(tamanho)}. O máximo é 5 MB."))
    }
    val tipo = contentResolver.getType(uri) ?: ""
    if (tipo !in TIPOS_CERTIDAO) {
        return Result.failure(IllegalArgumentException("Envie a certidão em PDF, JPG ou PNG."))
    }
    val bytes = try {
        contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (e: Exception) {
        null
    } ?: return Result.failure(IllegalArgumentException("Não foi possível ler o arquivo."))
    if (bytes.size > TAMANHO_MAXIMO_CERTIDAO) {
        return Result.failure(IllegalArgumentException("O arquivo tem ${tamanhoTexto(bytes.size.toLong())}. O máximo é 5 MB."))
    }
    return Result.success(ArquivoEscolhido(nome, tipo, bytes))
}

fun ArquivoEscolhido.comoParte(): MultipartBody.Part =
    MultipartBody.Part.createFormData("antecedentes", nome, bytes.toRequestBody(tipo.toMediaType()))

fun jsonParte(objeto: Any) =
    com.google.gson.Gson().toJson(objeto).toRequestBody("application/json; charset=utf-8".toMediaType())

fun tamanhoTexto(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale("pt", "BR"), "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes bytes"
}

fun cpfValido(cpf: String): Boolean {
    val n = cpf.filter { it.isDigit() }
    if (n.length != 11 || n.toSet().size == 1) return false
    fun digito(qtd: Int): Int {
        val soma = (0 until qtd).sumOf { (n[it] - '0') * (qtd + 1 - it) }
        val resto = (soma * 10) % 11
        return if (resto == 10) 0 else resto
    }
    return digito(9) == n[9] - '0' && digito(10) == n[10] - '0'
}

private fun EditText.aplicarMascara(modelo: String) {
    val maxDigitos = modelo.count { it == '#' }
    addTextChangedListener(object : TextWatcher {
        private var editando = false
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (editando || s == null) return
            editando = true
            val d = s.filter { it.isDigit() }.take(maxDigitos)
            val sb = StringBuilder()
            var i = 0
            for (c in modelo) {
                if (i >= d.length) break
                if (c == '#') sb.append(d[i++]) else sb.append(c)
            }
            s.replace(0, s.length, sb.toString())
            editando = false
        }
    })
}

fun EditText.aplicarMascaraCpf() = aplicarMascara("###.###.###-##")
fun EditText.aplicarMascaraData() = aplicarMascara("##/##/####")

fun dataParaIso(texto: String): String? {
    val d = texto.filter { it.isDigit() }
    if (d.length != 8) return null
    val dia = d.substring(0, 2).toInt()
    val mes = d.substring(2, 4).toInt()
    val ano = d.substring(4, 8).toInt()
    val cal = java.util.Calendar.getInstance()
    cal.isLenient = false
    return try {
        cal.clear()
        cal.set(ano, mes - 1, dia)
        cal.time
        String.format(Locale.US, "%04d-%02d-%02d", ano, mes, dia)
    } catch (e: Exception) {
        null
    }
}

fun idadeDe(iso: String): Int? {
    val partes = iso.split("-").mapNotNull { it.toIntOrNull() }
    if (partes.size != 3) return null
    val hoje = java.util.Calendar.getInstance()
    var idade = hoje.get(java.util.Calendar.YEAR) - partes[0]
    val mesHoje = hoje.get(java.util.Calendar.MONTH) + 1
    val diaHoje = hoje.get(java.util.Calendar.DAY_OF_MONTH)
    if (mesHoje < partes[1] || (mesHoje == partes[1] && diaHoje < partes[2])) idade--
    return idade
}
