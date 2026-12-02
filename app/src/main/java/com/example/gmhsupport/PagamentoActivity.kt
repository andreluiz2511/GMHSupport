package com.example.gmhsupport

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale

class PagamentoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "chamado_id"
        const val EXTRA_TITULO = "titulo"
        const val EXTRA_DEPOIS = "depois"
        const val EXTRA_TIPO = "tipo"
        const val EXTRA_ABRIR_CHECKOUT = "abrir_checkout"
    }

    private var chamadoId = 0L
    private var tipo = "principal"
    private var pagamento: PagamentoResponse? = null
    private var abrirCheckoutAoCarregar = false
    private var foiParaCheckout = false
    private var finalizado = false
    private var acompanhamento: Job? = null

    private lateinit var btnPagar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Sessao.estaLogado) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        prepararTela(R.layout.activity_pagamento)
        btnPagar = findViewById(R.id.btnPagar)

        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCopiar).setOnClickListener { copiarPix() }
        findViewById<View>(R.id.btnNovoPix).setOnClickListener { trocarForma("pix") }
        findViewById<View>(R.id.btnAbrirCheckout).setOnClickListener { abrirCheckout() }
        findViewById<View>(R.id.btnTrocarForma).setOnClickListener {
            trocarForma(if (pagamento?.meio == "pix") "cartao" else "pix")
        }
        btnPagar.setOnClickListener { verificar(manual = true) }

        lerIntent(intent)
    }

    override fun onNewIntent(novo: Intent) {
        super.onNewIntent(novo)
        setIntent(novo)
        lerIntent(novo)
    }

    private fun lerIntent(i: Intent) {
        val link = i.data
        if (link != null && link.scheme == "gmhsupport") {
            link.getQueryParameter("chamado")?.toLongOrNull()?.let { chamadoId = it }
            tipo = link.getQueryParameter("tipo") ?: tipo
            foiParaCheckout = true
        } else {
            chamadoId = i.getLongExtra(EXTRA_ID, chamadoId)
            tipo = i.getStringExtra(EXTRA_TIPO) ?: "principal"
            abrirCheckoutAoCarregar = i.getBooleanExtra(EXTRA_ABRIR_CHECKOUT, false)
        }
        val titulo = i.getStringExtra(EXTRA_TITULO)
        findViewById<TextView>(R.id.tvChamado).text =
            (if (tipo == "adicional") "Adicional · " else "") + "Chamado #%03d".format(chamadoId) +
                    (if (!titulo.isNullOrBlank()) " · $titulo" else "")
        findViewById<TextView>(R.id.tvExplicacaoPix).text =
            if (tipo == "adicional") "O técnico continua o atendimento assim que o pagamento for confirmado."
            else "O chamado entra na fila assim que o pagamento for confirmado."
    }

    override fun onResume() {
        super.onResume()
        if (finalizado || chamadoId == 0L) return
        if (foiParaCheckout) {
            foiParaCheckout = false
            verificar(manual = false)
        } else {
            carregar()
        }
        acompanhar()
    }

    override fun onPause() {
        super.onPause()
        acompanhamento?.cancel()
    }

    private fun acompanhar() {
        acompanhamento?.cancel()
        acompanhamento = lifecycleScope.launch {
            while (isActive && !finalizado) {
                delay(5000)
                try {
                    val r = RetrofitClient.api.pagamentoDoChamado(chamadoId, tipo)
                    val p = r.body()
                    if (r.isSuccessful && p != null && p.status == "pago") mostrar(p)
                } catch (e: IOException) {
                }
            }
        }
    }

    private fun carregar() {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.pagamentoDoChamado(chamadoId, tipo)
                val p = resposta.body()
                if (resposta.isSuccessful && p != null) {
                    mostrar(p)
                    if (abrirCheckoutAoCarregar && p.status == "pendente" && p.linkPagamento != null) {
                        abrirCheckoutAoCarregar = false
                        abrirCheckout()
                    }
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível carregar o pagamento."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                findViewById<View>(R.id.progresso).visibility = View.GONE
            }
        }
    }

    private fun verificar(manual: Boolean) {
        carregando(true)
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.verificarPagamento(chamadoId, tipo)
                val p = resposta.body()
                if (resposta.isSuccessful && p != null) {
                    mostrar(p)
                    if (manual && p.status != "pago") {
                        mostrarMensagem(p.mensagem ?: "Ainda não recebemos a confirmação do pagamento.")
                    }
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível consultar o pagamento."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                findViewById<View>(R.id.progresso).visibility = View.GONE
                carregando(false)
            }
        }
    }

    private fun trocarForma(forma: String) {
        carregando(true)
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.pagar(chamadoId, PagarRequest(forma), tipo)
                val p = resposta.body()
                if (resposta.isSuccessful && p != null) {
                    mostrar(p)
                    if (p.status == "pendente" && p.linkPagamento != null) abrirCheckout()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível trocar a forma de pagamento."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                carregando(false)
            }
        }
    }

    private fun mostrar(p: PagamentoResponse) {
        pagamento = p
        findViewById<TextView>(R.id.tvValor).text = dinheiro(p.valor)
        val painelPix = findViewById<View>(R.id.painelPix)
        val painelCartao = findViewById<View>(R.id.painelCartao)
        val trocar = findViewById<TextView>(R.id.btnTrocarForma)
        val tvMensagem = findViewById<TextView>(R.id.tvMensagem)

        when (p.status) {
            "pago" -> { concluido(); return }
            "estornado" -> {
                painelPix.visibility = View.GONE
                painelCartao.visibility = View.GONE
                trocar.visibility = View.GONE
                btnPagar.isEnabled = false
                tvMensagem.text = "Este pagamento foi devolvido."
                tvMensagem.visibility = View.VISIBLE
                return
            }
        }

        val ehPix = p.status == "aguardando_pix"
        painelPix.visibility = if (ehPix) View.VISIBLE else View.GONE
        painelCartao.visibility = if (ehPix) View.GONE else View.VISIBLE
        trocar.visibility = View.VISIBLE
        trocar.text = if (ehPix) "Prefiro pagar com cartão" else "Prefiro pagar com Pix"
        btnPagar.isEnabled = true

        val msg = p.mensagem
        val mostrarMsg = !msg.isNullOrBlank() && !msg.startsWith("Aguardando")
        tvMensagem.visibility = if (mostrarMsg) View.VISIBLE else View.GONE
        tvMensagem.text = msg ?: ""
        tvMensagem.setTextColor(Color.parseColor(if (msg?.contains("recusado", true) == true) "#D47F7F" else "#DDA15E"))

        if (ehPix) {
            val expirou = msg?.contains("expirou", true) == true
            val codigo = p.codigoPix ?: ""
            findViewById<TextView>(R.id.tvCodigoPix).text = codigo
            val qr = findViewById<ImageView>(R.id.ivQrPix)
            qr.setImageBitmap(if (codigo.isNotEmpty() && !expirou) gerarQrCode(codigo) else null)
            qr.alpha = if (expirou) 0.2f else 1f
            findViewById<View>(R.id.btnCopiar).visibility = if (expirou) View.GONE else View.VISIBLE
            findViewById<View>(R.id.btnNovoPix).visibility = if (expirou) View.VISIBLE else View.GONE
            findViewById<TextView>(R.id.tvValidade).text = when {
                expirou -> "Código expirado"
                p.pixExpiraEm != null -> "Válido até ${horaDe(p.pixExpiraEm)}"
                else -> ""
            }
        }
    }

    private fun abrirCheckout() {
        val link = pagamento?.linkPagamento ?: return
        try {
            foiParaCheckout = true
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
        } catch (e: ActivityNotFoundException) {
            foiParaCheckout = false
            mostrarMensagem("Nenhum navegador encontrado para abrir o Mercado Pago.")
        }
    }

    private fun copiarPix() {
        val codigo = pagamento?.codigoPix ?: return
        val area = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        area.setPrimaryClip(ClipData.newPlainText("Pix", codigo))
        mostrarMensagem("Código Pix copiado. Cole no app do seu banco.")
    }

    private fun horaDe(iso: String): String {
        val data = lerData(iso) ?: return ""
        return SimpleDateFormat("HH:mm", Locale.US).format(data)
    }

    private fun concluido() {
        if (finalizado) return
        finalizado = true
        acompanhamento?.cancel()
        val depois: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_DEPOIS, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_DEPOIS)
        }
        if (depois != null) {
            startActivity(depois)
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Pagamento confirmado!")
            .setMessage(if (tipo == "adicional") "Adicional pago. O técnico vai continuar o atendimento."
                        else "Seu chamado entrou na fila de atendimento.")
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ -> finish() }
            .show()
    }

    private fun carregando(sim: Boolean) {
        btnPagar.isEnabled = !sim && pagamento?.status != "estornado"
        btnPagar.text = if (sim) "CONSULTANDO..." else "JÁ PAGUEI"
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
