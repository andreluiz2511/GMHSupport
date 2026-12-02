package com.example.gmhsupport

import android.app.Activity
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.io.IOException

class DetalheChamadoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "chamado_id"
    }

    private var chamadoId = 0L
    private var chamado: ChamadoResponse? = null
    private var pagamento: PagamentoResponse? = null
    private var jaAvaliado = false

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var conteudo: View
    private lateinit var barraAcoes: View
    private lateinit var btnCancelar: MaterialButton
    private lateinit var btnPrincipal: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_detalhe_chamado)

        chamadoId = intent.getLongExtra(EXTRA_ID, 0L)

        swipe = findViewById(R.id.swipe)
        conteudo = findViewById(R.id.conteudo)
        barraAcoes = findViewById(R.id.barraAcoes)
        btnCancelar = findViewById(R.id.btnCancelar)
        btnPrincipal = findViewById(R.id.btnPrincipal)

        findViewById<TextView>(R.id.tvNumero).text = "#%03d".format(chamadoId)
        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }

        swipe.setColorSchemeColors(Color.parseColor("#5980A6"))
        swipe.setProgressBackgroundColorSchemeColor(Color.parseColor("#161A1D"))
        swipe.setOnRefreshListener { carregar() }

        btnCancelar.setOnClickListener { confirmarCancelamento() }
        btnPrincipal.setOnClickListener { acaoPrincipal() }
    }

    override fun onResume() {
        super.onResume()
        carregar()
    }

    private fun carregar() {
        swipe.isRefreshing = true

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.chamado(chamadoId)
                val c = resposta.body()
                if (!resposta.isSuccessful || c == null) {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível carregar o chamado (código ${resposta.code()})."))
                    return@launch
                }
                chamado = c

                val respostaHist = RetrofitClient.api.historico(chamadoId)
                val historico = if (respostaHist.isSuccessful) {
                    respostaHist.body()?.lista<HistoricoResponse>() ?: emptyList()
                } else emptyList()

                val respostaPg = RetrofitClient.api.pagamentoDoChamado(chamadoId)
                pagamento = if (respostaPg.isSuccessful) respostaPg.body() else null

                var codigo: CodigoResponse? = null
                if (c.codigoPendente == true) {
                    val respostaCod = RetrofitClient.api.codigoDoChamado(chamadoId)
                    if (respostaCod.isSuccessful) codigo = respostaCod.body()
                }

                var avaliacao: AvaliacaoResponse? = null
                if (c.statusId == 4L) {
                    val respostaAv = RetrofitClient.api.avaliacaoDoChamado(chamadoId)
                    if (respostaAv.isSuccessful) avaliacao = respostaAv.body()
                }
                jaAvaliado = avaliacao != null

                mostrarCabecalhoChamado(c)
                mostrarCodigo(codigo)
                mostrarAdicional(c, souTecnico = false)
                configurarBotoesAdicional(c)
                mostrarTecnico(c)
                mostrarLocal(c, mostrarRota = false) {}
                findViewById<View>(R.id.btnPedirAdicional).visibility = View.GONE
                mostrarPagamento(pagamento)
                mostrarHistorico(c, historico, souTecnico = false)
                mostrarAvaliacao(avaliacao, "SUA AVALIAÇÃO")
                mostrarAcoes(c)
                conteudo.visibility = View.VISIBLE
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor. Puxe para baixo para tentar de novo.")
            } finally {
                swipe.isRefreshing = false
            }
        }
    }

    private fun mostrarTecnico(c: ChamadoResponse) {
        val tvIniciais = findViewById<TextView>(R.id.tvIniciaisTecnico)
        val tvNome = findViewById<TextView>(R.id.tvNomeTecnico)
        val tvInfo = findViewById<TextView>(R.id.tvInfoTecnico)
        val nomeTecnico = c.tecnicoNome
        if (nomeTecnico != null) {
            tvIniciais.text = iniciais(nomeTecnico)
            tvNome.text = nomeTecnico
            tvInfo.text = "Técnico responsável · desde ${dataCurta(lerData(c.dataAtendimento)).lowercase()}"
        } else if (pixPendente()) {
            tvIniciais.text = "?"
            tvNome.text = "Aguardando pagamento"
            tvInfo.text = "O chamado entra na fila assim que o pagamento for confirmado"
        } else {
            tvIniciais.text = "?"
            tvNome.text = "Aguardando técnico"
            tvInfo.text = "Seu chamado está na fila de atendimento"
        }
    }

    private fun pixPendente(): Boolean = pagamento?.status == "aguardando_pix" || pagamento?.status == "pendente"

    private fun mostrarCodigo(codigo: CodigoResponse?) {
        val card = findViewById<View>(R.id.cardCodigo)
        val numero = codigo?.codigo
        if (numero == null) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        findViewById<View>(R.id.btnCodigo).visibility = View.GONE
        findViewById<TextView>(R.id.tvCodigo).text = numero
        val ate = lerData(codigo?.expiraEm)?.let { " Válido até " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(it) + "." } ?: ""
        findViewById<TextView>(R.id.tvCodigoInfo).text =
            "O técnico terminou o serviço. Fale este código para ele concluir o atendimento.$ate"
    }

    private fun configurarBotoesAdicional(c: ChamadoResponse) {
        val acoes = findViewById<View>(R.id.acoesAdicional)
        val btnSec = findViewById<MaterialButton>(R.id.btnAdicionalSecundario)
        val btnPri = findViewById<MaterialButton>(R.id.btnAdicionalPrincipal)
        when {
            c.statusId == 6L && c.statusAdicional == "pendente" -> {
                acoes.visibility = View.VISIBLE
                btnSec.visibility = View.VISIBLE
                btnSec.text = "RECUSAR"
                btnPri.text = "ACEITAR E PAGAR"
                btnSec.setOnClickListener { confirmarRecusaAdicional() }
                btnPri.setOnClickListener { escolherPagamentoAdicional() }
            }
            c.statusAdicional == "aceito" &&
                (c.statusPagamentoAdicional == "aguardando_pix" || c.statusPagamentoAdicional == "pendente") -> {
                acoes.visibility = View.VISIBLE
                btnSec.visibility = View.GONE
                btnPri.text = "PAGAR ADICIONAL"
                btnPri.setOnClickListener { abrirPix("adicional") }
            }
            else -> acoes.visibility = View.GONE
        }
    }

    private fun escolherPagamentoAdicional() {
        val valor = dinheiro(chamado?.valorAdicional)
        MaterialAlertDialogBuilder(this)
            .setTitle("Pagar adicional de $valor")
            .setItems(arrayOf("Pix", "Cartão de crédito ou débito")) { _, i ->
                aceitarAdicional(if (i == 0) "pix" else "cartao")
            }
            .show()
    }

    private fun aceitarAdicional(forma: String) {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.aceitarAdicional(chamadoId, AdicionalAceitarRequest(forma))
                val c = resposta.body()
                if (resposta.isSuccessful && c != null) {
                    abrirPix("adicional", abrirCheckout = forma == "cartao")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível aceitar o adicional."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun confirmarRecusaAdicional() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Recusar o adicional?")
            .setMessage("O técnico vai decidir se continua pelo valor original ou se cancela o atendimento. Se cancelar, você recebe o estorno do que pagou.")
            .setNegativeButton("Voltar", null)
            .setPositiveButton("Recusar") { _, _ ->
                lifecycleScope.launch {
                    try {
                        val resposta = RetrofitClient.api.recusarAdicional(chamadoId)
                        if (resposta.isSuccessful) {
                            mostrarMensagem("Adicional recusado.")
                            carregar()
                        } else {
                            mostrarMensagem(mensagemErro(resposta, "Não foi possível recusar."))
                        }
                    } catch (e: IOException) {
                        mostrarMensagem("Sem conexão com o servidor.")
                    }
                }
            }
            .show()
    }

    private fun abrirPix(tipo: String, abrirCheckout: Boolean = false) {
        val c = chamado ?: return
        val intent = Intent(this, PagamentoActivity::class.java)
        intent.putExtra(PagamentoActivity.EXTRA_ID, c.id)
        intent.putExtra(PagamentoActivity.EXTRA_TITULO, c.titulo)
        intent.putExtra(PagamentoActivity.EXTRA_TIPO, tipo)
        intent.putExtra(PagamentoActivity.EXTRA_ABRIR_CHECKOUT, abrirCheckout)
        startActivity(intent)
    }

    private fun mostrarAcoes(c: ChamadoResponse) {
        when {
            (c.statusId == 1L) && pixPendente() -> {
                barraAcoes.visibility = View.VISIBLE
                btnCancelar.visibility = View.VISIBLE
                btnPrincipal.text = "PAGAR · ${dinheiro(pagamento?.valor)}"
            }
            c.statusId == 1L || c.statusId == 2L || c.statusId == 3L || c.statusId == 6L -> {
                barraAcoes.visibility = View.VISIBLE
                btnCancelar.visibility = View.VISIBLE
                btnPrincipal.text = "RESPONDER"
            }
            c.statusId == 4L && !jaAvaliado -> {
                barraAcoes.visibility = View.VISIBLE
                btnCancelar.visibility = View.GONE
                btnPrincipal.text = "AVALIAR ATENDIMENTO"
            }
            else -> barraAcoes.visibility = View.GONE
        }
    }

    private fun acaoPrincipal() {
        val c = chamado ?: return
        when {
            c.statusId == 1L && pixPendente() -> abrirPix("principal")
            c.statusId == 4L -> {
                val intent = Intent(this, AvaliarActivity::class.java)
                intent.putExtra(AvaliarActivity.EXTRA_ID, c.id)
                intent.putExtra(AvaliarActivity.EXTRA_TECNICO, c.tecnicoNome)
                intent.putExtra(AvaliarActivity.EXTRA_ATENDIMENTO, c.dataAtendimento)
                intent.putExtra(AvaliarActivity.EXTRA_FECHAMENTO, c.dataFechamento)
                startActivity(intent)
            }
            else -> abrirResposta()
        }
    }

    private fun abrirResposta() {
        val visual = layoutInflater.inflate(R.layout.dialog_mensagem, null)
        val etMensagem = visual.findViewById<TextInputEditText>(R.id.etMensagem)

        MaterialAlertDialogBuilder(this)
            .setTitle("Responder")
            .setView(visual)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar") { _, _ ->
                val texto = etMensagem.text.toString().trim()
                if (texto.isEmpty()) mostrarMensagem("Escreva uma mensagem antes de enviar.")
                else enviarMensagem(texto)
            }
            .show()
    }

    private fun enviarMensagem(texto: String) {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.enviarMensagem(chamadoId, MensagemRequest(texto))
                if (resposta.isSuccessful) {
                    mostrarMensagem("Mensagem enviada.")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível enviar a mensagem."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun confirmarCancelamento() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cancelar chamado?")
            .setMessage(
                if (pagamento?.status == "pago")
                    "O chamado será encerrado e o valor de ${dinheiro(pagamento?.valor)} será estornado. Essa ação não pode ser desfeita."
                else "O chamado será encerrado e sairá da fila de atendimento. Essa ação não pode ser desfeita."
            )
            .setNegativeButton("Voltar", null)
            .setPositiveButton("Cancelar chamado") { _, _ -> cancelar() }
            .show()
    }

    private fun cancelar() {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.cancelarChamado(chamadoId)
                if (resposta.isSuccessful) {
                    mostrarMensagem(if (pagamento?.status == "pago") "Chamado cancelado. Valor estornado." else "Chamado cancelado.")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível cancelar o chamado."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
