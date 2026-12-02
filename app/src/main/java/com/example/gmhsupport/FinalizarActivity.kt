package com.example.gmhsupport

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import java.io.IOException

class FinalizarActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "chamado_id"
        const val EXTRA_TITULO = "titulo"
        const val EXTRA_CLIENTE = "cliente"
        const val EXTRA_ATENDIMENTO = "atendimento"
        const val EXTRA_DIRETO_NO_CODIGO = "direto_no_codigo"
    }

    private var chamadoId = 0L
    private var noPassoCodigo = false

    private lateinit var tilSolucao: TextInputLayout
    private lateinit var tilCodigo: TextInputLayout
    private lateinit var etSolucao: TextInputEditText
    private lateinit var etCodigo: TextInputEditText
    private lateinit var btnFinalizar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_finalizar)

        chamadoId = intent.getLongExtra(EXTRA_ID, 0L)
        val titulo = intent.getStringExtra(EXTRA_TITULO) ?: ""
        val cliente = intent.getStringExtra(EXTRA_CLIENTE) ?: "cliente"
        val atendimento = intent.getStringExtra(EXTRA_ATENDIMENTO)

        tilSolucao = findViewById(R.id.tilSolucao)
        tilCodigo = findViewById(R.id.tilCodigo)
        etSolucao = findViewById(R.id.etSolucao)
        etCodigo = findViewById(R.id.etCodigo)
        btnFinalizar = findViewById(R.id.btnFinalizar)

        findViewById<TextView>(R.id.tvChamado).text = "#%03d · %s".format(chamadoId, titulo)
        val minutos = lerData(atendimento)?.let { (System.currentTimeMillis() - it.time) / 60_000 }
        findViewById<TextView>(R.id.tvResumo).text =
            if (minutos != null && minutos >= 0) "Cliente: $cliente · em atendimento há ${duracaoTexto(minutos)}"
            else "Cliente: $cliente"

        findViewById<TextView>(R.id.lblSolucao).text = HtmlCompat.fromHtml(
            "Solução aplicada <font color='#D47F7F'>*</font>", HtmlCompat.FROM_HTML_MODE_LEGACY
        )

        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnNovoCodigo).setOnClickListener { mostrarPasso(codigo = false) }
        btnFinalizar.setOnClickListener { if (noPassoCodigo) confirmarCodigo() else gerarCodigo() }

        mostrarPasso(codigo = intent.getBooleanExtra(EXTRA_DIRETO_NO_CODIGO, false))
    }

    private fun mostrarPasso(codigo: Boolean) {
        noPassoCodigo = codigo
        val solucaoVisivel = if (codigo) View.GONE else View.VISIBLE
        findViewById<View>(R.id.lblSolucao).visibility = solucaoVisivel
        tilSolucao.visibility = solucaoVisivel
        findViewById<View>(R.id.painelCodigo).visibility = if (codigo) View.VISIBLE else View.GONE
        btnFinalizar.isEnabled = true
        btnFinalizar.text = if (codigo) "CONFIRMAR E FINALIZAR" else "GERAR CÓDIGO PARA O CLIENTE"
        if (codigo) {
            etCodigo.setText("")
            tilCodigo.error = null
            etCodigo.requestFocus()
        }
    }

    private fun gerarCodigo() {
        val solucao = etSolucao.text.toString().trim()
        tilSolucao.error = null
        if (solucao.length < 10) {
            tilSolucao.error = "Descreva a solução (mínimo 10 caracteres)"
            return
        }

        btnFinalizar.isEnabled = false
        btnFinalizar.text = "GERANDO..."
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.solicitarCodigo(chamadoId, SolicitarCodigoRequest(solucao))
                if (resposta.isSuccessful) {
                    mostrarPasso(codigo = true)
                    return@launch
                }
                mostrarMensagem(mensagemErro(resposta, "Não foi possível gerar o código."))
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
            mostrarPasso(codigo = false)
        }
    }

    private fun confirmarCodigo() {
        val codigo = etCodigo.text.toString().trim()
        tilCodigo.error = null
        if (codigo.length != 6) {
            tilCodigo.error = "O código tem 6 números"
            return
        }

        btnFinalizar.isEnabled = false
        btnFinalizar.text = "FINALIZANDO..."
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.finalizar(chamadoId, FinalizarRequest(codigo))
                if (resposta.isSuccessful) {
                    Toast.makeText(this@FinalizarActivity, "Chamado finalizado!", Toast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }
                val erro = mensagemErro(resposta, "Código incorreto.")
                tilCodigo.error = erro
                if (erro.contains("novo código", ignoreCase = true)) {
                    mostrarMensagem(erro)
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
            btnFinalizar.isEnabled = true
            btnFinalizar.text = "CONFIRMAR E FINALIZAR"
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
