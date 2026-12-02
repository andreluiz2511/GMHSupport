package com.example.gmhsupport

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.chip.Chip
import org.json.JSONObject
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun AppCompatActivity.prepararTela(layout: Int) {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
    )
    setContentView(layout)
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
        val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
        v.setPadding(barras.left, barras.top, barras.right, maxOf(barras.bottom, teclado.bottom))
        insets
    }
}

fun Context.dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

fun mensagemErro(resposta: Response<*>, padrao: String): String {
    return try {
        val corpo = resposta.errorBody()?.string() ?: return padrao
        val json = JSONObject(corpo)
        json.optString("mensagem").ifBlank { json.optString("detail") }.ifBlank { padrao }
    } catch (e: Exception) {
        padrao
    }
}

fun iniciais(nome: String): String {
    val partes = nome.trim().split(" ").filter { it.isNotBlank() }
    return when {
        partes.isEmpty() -> "?"
        partes.size == 1 -> partes[0].take(2).uppercase()
        else -> "${partes.first()[0]}${partes.last()[0]}".uppercase()
    }
}

fun saudacao(): String {
    val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hora < 12 -> "Bom dia,"
        hora < 18 -> "Boa tarde,"
        else -> "Boa noite,"
    }
}

fun nomeStatus(statusId: Long?): String = when (statusId) {
    1L -> "Aberto"
    2L -> "Em atendimento"
    3L -> "Aguardando"
    4L -> "Resolvido"
    5L -> "Cancelado"
    6L -> "Aguardando adicional"
    else -> "—"
}

fun corStatus(statusId: Long?): Int = Color.parseColor(
    when (statusId) {
        1L -> "#94BCE3"
        2L -> "#DDA15E"
        3L -> "#A396D4"
        4L -> "#74B58E"
        6L -> "#E0C36A"
        else -> "#9AA3AD"
    }
)

fun nomePrioridade(prioridade: String?): String = when (prioridade) {
    "urgente" -> "Crítico"
    "alta" -> "Alta"
    "media" -> "Médio"
    "baixa" -> "Baixa"
    else -> "—"
}

fun corPrioridadeHex(prioridade: String?): String = when (prioridade) {
    "urgente" -> "#D47F7F"
    "alta" -> "#DDA15E"
    else -> "#B3FFFFFF"
}

fun fundoEtiqueta(context: Context, cor: Int): GradientDrawable {
    val borda = context.resources.displayMetrics.density.toInt().coerceAtLeast(1)
    return GradientDrawable().apply {
        setColor(ColorUtils.setAlphaComponent(cor, 51))
        setStroke(borda, ColorUtils.setAlphaComponent(cor, 77))
    }
}

fun prazoHoras(prioridade: String?): Int = when (prioridade) {
    "urgente" -> 2
    "alta" -> 4
    "media" -> 24
    else -> 48
}

fun vencimento(dataAberturaIso: String?, prioridade: String?): Date? {
    val abertura = lerData(dataAberturaIso) ?: return null
    return Date(abertura.time + prazoHoras(prioridade) * 3_600_000L)
}

fun lerData(dataIso: String?): Date? {
    if (dataIso.isNullOrBlank()) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(dataIso.take(19))
    } catch (e: Exception) {
        null
    }
}

fun dataCurta(data: Date?, antesDaHora: String = ""): String {
    if (data == null) return ""
    val hora = SimpleDateFormat("HH:mm", Locale.US).format(data)
    val alvo = Calendar.getInstance().apply { time = data }
    fun mesmoDia(diferenca: Int): Boolean {
        val dia = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, diferenca) }
        return dia.get(Calendar.YEAR) == alvo.get(Calendar.YEAR) &&
            dia.get(Calendar.DAY_OF_YEAR) == alvo.get(Calendar.DAY_OF_YEAR)
    }
    val dia = when {
        mesmoDia(0) -> "Hoje"
        mesmoDia(-1) -> "Ontem"
        mesmoDia(1) -> "Amanhã"
        else -> SimpleDateFormat("dd/MM", Locale.US).format(data)
    }
    return "$dia, $antesDaHora$hora"
}

fun duracaoTexto(minutos: Long): String {
    val h = minutos / 60
    val m = minutos % 60
    return if (h > 0) "${h}h %02dmin".format(m) else "${m}min"
}

fun minutosEntre(inicioIso: String?, fimIso: String?): Long? {
    val inicio = lerData(inicioIso) ?: return null
    val fim = lerData(fimIso) ?: return null
    return (fim.time - inicio.time) / 60_000
}

fun tempoRelativo(dataIso: String?): String {
    val data = lerData(dataIso) ?: return ""
    val minutos = (System.currentTimeMillis() - data.time) / 60000
    return when {
        minutos < 1 -> "Agora"
        minutos < 60 -> "Há $minutos min"
        minutos < 120 -> "Há 1 hora"
        minutos < 1440 -> "Há ${minutos / 60} horas"
        minutos < 2880 -> "Ontem"
        else -> "Há ${minutos / 1440} dias"
    }
}

fun EditText.aplicarMascaraTelefone() {
    addTextChangedListener(object : TextWatcher {
        private var editando = false
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (editando || s == null) return
            editando = true
            val d = s.filter { it.isDigit() }.take(11).toString()
            val formatado = when {
                d.isEmpty() -> ""
                d.length <= 2 -> "($d"
                d.length <= 6 -> "(${d.take(2)}) ${d.drop(2)}"
                d.length <= 10 -> "(${d.take(2)}) ${d.substring(2, 6)}-${d.drop(6)}"
                else -> "(${d.take(2)}) ${d.substring(2, 7)}-${d.drop(7)}"
            }
            s.replace(0, s.length, formatado)
            editando = false
        }
    })
}

fun criarChip(context: Context, texto: String): Chip {
    return Chip(context).apply {
        text = texto
        isCheckable = true
        isCheckedIconVisible = false
        setEnsureMinTouchTargetSize(false)
        chipMinHeight = context.dp(28).toFloat()
        shapeAppearanceModel = shapeAppearanceModel.withCornerSize(context.dp(2).toFloat())
        chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.chip_fundo)
        chipStrokeColor = ContextCompat.getColorStateList(context, R.color.chip_borda)
        chipStrokeWidth = context.dp(1).toFloat()
        setTextColor(ContextCompat.getColorStateList(context, R.color.chip_texto))
        typeface = ResourcesCompat.getFont(context, R.font.barlow_semibold)
        textSize = 14f
    }
}

fun dinheiro(valor: Double?): String =
    java.text.NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(valor ?: 0.0)
        .replace(' ', ' ')

fun nomeStatusPagamento(status: String?): String = when (status) {
    "pago" -> "Pago"
    "aguardando_pix" -> "Aguardando Pix"
    "estornado" -> "Estornado"
    else -> "Aguardando pagamento"
}

fun corStatusPagamento(status: String?): Int = Color.parseColor(
    when (status) {
        "pago" -> "#74B58E"
        "aguardando_pix" -> "#DDA15E"
        "estornado" -> "#9AA3AD"
        else -> "#DDA15E"
    }
)

fun nomeFormaPagamento(forma: String?): String = when (forma) {
    "pix" -> "Pix"
    "credito" -> "Cartão de crédito"
    "debito" -> "Cartão de débito"
    else -> "—"
}

fun pesoPrioridade(prioridade: String?): Int = when (prioridade) {
    "urgente" -> 0
    "alta" -> 1
    "media" -> 2
    else -> 3
}

fun kmTexto(km: Double?): String =
    if (km == null) "—" else String.format(Locale.forLanguageTag("pt-BR"), "%.1f km", km)

fun EditText.aplicarMascaraDinheiro(): () -> Double {
    var centavos = 0L
    addTextChangedListener(object : TextWatcher {
        private var editando = false
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (editando || s == null) return
            editando = true
            centavos = s.filter { it.isDigit() }.toString().take(7).toLongOrNull() ?: 0L
            val texto = if (centavos == 0L) "" else dinheiro(centavos / 100.0).removePrefix("R$").trim()
            s.replace(0, s.length, texto)
            editando = false
        }
    })
    return { centavos / 100.0 }
}
