package com.example.gmhsupport

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.io.IOException

class AvaliarActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "chamado_id"
        const val EXTRA_TECNICO = "tecnico"
        const val EXTRA_ATENDIMENTO = "atendimento"
        const val EXTRA_FECHAMENTO = "fechamento"

        private val TEXTOS_NOTA = listOf(
            "Ruim — não resolveu",
            "Fraco — resolveu com dificuldade",
            "Regular — poderia ser melhor",
            "Bom — resolveu o que eu precisava",
            "Excelente — superou o esperado"
        )

        private val TAGS = listOf(
            "Rápido", "Educado", "Resolveu de primeira", "Explicou bem", "Demorou para assumir"
        )
    }

    private var chamadoId = 0L
    private var nota = 0
    private val caixasEstrela = mutableListOf<TextView>()

    private lateinit var tvNotaTexto: TextView
    private lateinit var chipsTags: ChipGroup
    private lateinit var etComentario: TextInputEditText
    private lateinit var btnEnviar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_avaliar)

        chamadoId = intent.getLongExtra(EXTRA_ID, 0L)
        val tecnico = intent.getStringExtra(EXTRA_TECNICO)
        val atendimento = intent.getStringExtra(EXTRA_ATENDIMENTO)
        val fechamento = intent.getStringExtra(EXTRA_FECHAMENTO)

        tvNotaTexto = findViewById(R.id.tvNotaTexto)
        chipsTags = findViewById(R.id.chipsTags)
        etComentario = findViewById(R.id.etComentario)
        btnEnviar = findViewById(R.id.btnEnviar)

        findViewById<TextView>(R.id.tvChamado).text = "Chamado #%03d".format(chamadoId)
        findViewById<TextView>(R.id.tvIniciaisTecnico).text = if (tecnico != null) iniciais(tecnico) else "?"
        val minutos = minutosEntre(atendimento, fechamento)
        val nomeTecnico = tecnico ?: "nossa equipe"
        findViewById<TextView>(R.id.tvResumo).text =
            if (minutos != null) "Resolvido por $nomeTecnico em ${duracaoTexto(minutos)}"
            else "Resolvido por $nomeTecnico"

        montarEstrelas()
        TAGS.forEach { chipsTags.addView(criarChip(this, it)) }

        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }
        btnEnviar.setOnClickListener { enviar() }
    }

    private fun montarEstrelas() {
        val linha = findViewById<LinearLayout>(R.id.estrelas)
        for (i in 1..5) {
            val caixa = TextView(this).apply {
                text = "★"
                textSize = 26f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#4DFFFFFF"))
                background = fundoEtiqueta(this@AvaliarActivity, Color.parseColor("#4DFFFFFF"))
                contentDescription = "Nota $i"
                setOnClickListener { escolherNota(i) }
            }
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            if (i > 1) params.marginStart = dp(8)
            linha.addView(caixa, params)
            caixasEstrela.add(caixa)
        }
    }

    private fun escolherNota(valor: Int) {
        nota = valor
        val azul = Color.parseColor("#5980A6")
        val apagada = Color.parseColor("#4DFFFFFF")
        caixasEstrela.forEachIndexed { indice, caixa ->
            val acesa = indice < valor
            caixa.setTextColor(if (acesa) Color.parseColor("#94BCE3") else apagada)
            caixa.background = fundoEtiqueta(this, if (acesa) azul else apagada)
        }
        tvNotaTexto.text = TEXTOS_NOTA[valor - 1]
        tvNotaTexto.setTextColor(Color.parseColor("#94BCE3"))
        tvNotaTexto.typeface = ResourcesCompat.getFont(this, R.font.barlow_semibold)
        btnEnviar.isEnabled = true
    }

    private fun enviar() {
        if (nota == 0) {
            mostrarMensagem("Escolha uma nota de 1 a 5.")
            return
        }

        val tags = chipsTags.checkedChipIds.mapNotNull { id ->
            chipsTags.findViewById<Chip>(id)?.text?.toString()
        }
        val texto = etComentario.text.toString().trim()
        val comentario = buildString {
            if (tags.isNotEmpty()) append(tags.joinToString(", ", "[", "]"))
            if (tags.isNotEmpty() && texto.isNotEmpty()) append(" ")
            append(texto)
        }.ifEmpty { null }

        btnEnviar.isEnabled = false
        btnEnviar.text = "ENVIANDO..."

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.avaliar(AvaliacaoRequest(chamadoId, nota, comentario))
                if (resposta.isSuccessful) {
                    Toast.makeText(this@AvaliarActivity, "Obrigado pela avaliação!", Toast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }
                mostrarMensagem(mensagemErro(resposta, "Não foi possível enviar a avaliação."))
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
            btnEnviar.isEnabled = true
            btnEnviar.text = "ENVIAR AVALIAÇÃO"
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
