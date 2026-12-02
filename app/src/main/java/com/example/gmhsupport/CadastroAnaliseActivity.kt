package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.io.IOException

class CadastroAnaliseActivity : AppCompatActivity() {

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var tvTitulo: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvExplicacao: TextView
    private lateinit var tvMotivo: TextView
    private lateinit var btnReenviar: MaterialButton

    private val escolherArquivo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lerCertidao(uri)
            .onSuccess { reenviar(it) }
            .onFailure { mostrarMensagem(it.message ?: "Arquivo inválido.") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_cadastro_analise)

        swipe = findViewById(R.id.main)
        tvTitulo = findViewById(R.id.tvTitulo)
        tvStatus = findViewById(R.id.tvStatus)
        tvExplicacao = findViewById(R.id.tvExplicacao)
        tvMotivo = findViewById(R.id.tvMotivo)
        btnReenviar = findViewById(R.id.btnReenviar)

        findViewById<TextView>(R.id.tvOla).text = "${saudacao().uppercase()}, ${Sessao.nome.substringBefore(" ").uppercase()}"
        swipe.setOnRefreshListener { carregar() }
        findViewById<View>(R.id.btnAtualizar).setOnClickListener { carregar() }
        btnReenviar.setOnClickListener { escolherArquivo.launch(TIPOS_CERTIDAO) }
        findViewById<View>(R.id.btnSair).setOnClickListener {
            Sessao.sair()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        mostrarStatus("pendente", null)
    }

    override fun onResume() {
        super.onResume()
        carregar()
    }

    private fun carregar() {
        swipe.isRefreshing = true
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.tecnicoMe()
                val tecnico = resposta.body()
                if (resposta.isSuccessful && tecnico != null) {
                    if (tecnico.statusCadastro == "aprovado") {
                        abrirAreaDoTecnico()
                        return@launch
                    }
                    mostrarStatus(tecnico.statusCadastro, tecnico.motivoRecusa)
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível consultar o cadastro."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                swipe.isRefreshing = false
            }
        }
    }

    private fun mostrarStatus(status: String?, motivo: String?) {
        val recusado = status == "recusado"
        val cor = Color.parseColor(if (recusado) "#D47F7F" else "#DDA15E")
        tvTitulo.text = if (recusado) "Cadastro não aprovado" else "Cadastro em análise"
        tvStatus.text = if (recusado) "RECUSADO" else "EM ANÁLISE"
        tvStatus.setTextColor(cor)
        tvStatus.background = fundoEtiqueta(this, cor)
        tvExplicacao.text = if (recusado)
            "A administração não conseguiu aprovar seu cadastro. Veja o motivo abaixo, emita uma nova certidão se for o caso e envie de novo."
        else
            "Recebemos seus dados e a certidão de antecedentes. Assim que a administração aprovar, a fila de chamados libera aqui. Puxe a tela para baixo para atualizar."
        findViewById<View>(R.id.painelMotivo).visibility = if (recusado && !motivo.isNullOrBlank()) View.VISIBLE else View.GONE
        tvMotivo.text = motivo ?: ""
        btnReenviar.visibility = if (recusado) View.VISIBLE else View.GONE
    }

    private fun reenviar(arquivo: ArquivoEscolhido) {
        btnReenviar.isEnabled = false
        btnReenviar.text = "ENVIANDO..."
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.reenviarCertidao(arquivo.comoParte())
                val tecnico = resposta.body()
                if (resposta.isSuccessful && tecnico != null) {
                    mostrarStatus(tecnico.statusCadastro, tecnico.motivoRecusa)
                    mostrarMensagem("Certidão enviada! Seu cadastro voltou para análise.")
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível enviar o arquivo."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                btnReenviar.isEnabled = true
                btnReenviar.text = "ENVIAR NOVA CERTIDÃO"
            }
        }
    }

    private fun abrirAreaDoTecnico() {
        Sessao.atualizarRole("ROLE_TECNICO")
        val intent = Intent(this, TecnicoActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(swipe, mensagem, Snackbar.LENGTH_LONG).show()
    }
}
