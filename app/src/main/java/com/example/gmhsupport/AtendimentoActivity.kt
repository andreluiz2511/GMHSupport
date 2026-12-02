package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.io.IOException

class AtendimentoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "chamado_id"
    }

    private var chamadoId = 0L
    private var chamado: ChamadoResponse? = null

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var conteudo: View
    private lateinit var barraAcoes: View
    private lateinit var btnSecundario: MaterialButton
    private lateinit var btnPrincipal: MaterialButton

    private var depoisDaPermissao: (() -> Unit)? = null
    private val pedirPermissao = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) depoisDaPermissao?.invoke()
        else mostrarMensagem("A localização é obrigatória para atender chamados.")
        depoisDaPermissao = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_detalhe_chamado)

        chamadoId = intent.getLongExtra(EXTRA_ID, 0L)

        swipe = findViewById(R.id.swipe)
        conteudo = findViewById(R.id.conteudo)
        barraAcoes = findViewById(R.id.barraAcoes)
        btnSecundario = findViewById(R.id.btnCancelar)
        btnPrincipal = findViewById(R.id.btnPrincipal)

        findViewById<TextView>(R.id.tvNumero).text = "#%03d".format(chamadoId)
        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }

        swipe.setColorSchemeColors(Color.parseColor("#5980A6"))
        swipe.setProgressBackgroundColorSchemeColor(Color.parseColor("#161A1D"))
        swipe.setOnRefreshListener { carregar() }

        btnSecundario.text = "RESPONDER"
        btnSecundario.setOnClickListener { abrirResposta() }
        btnPrincipal.setOnClickListener { acaoPrincipal() }
        findViewById<View>(R.id.btnPedirAdicional).setOnClickListener { pedirAdicional() }
        findViewById<View>(R.id.btnCodigo).setOnClickListener { abrirFinalizar(direto = true) }
    }

    override fun onResume() {
        super.onResume()
        carregar()
    }

    private fun carregar() {
        swipe.isRefreshing = true

        lifecycleScope.launch {
            try {
                val meuId = garantirMeuIdTecnico()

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

                var pagamento: PagamentoResponse? = null
                if (c.tecnicoId != null && c.tecnicoId == meuId) {
                    val respostaPg = RetrofitClient.api.pagamentoDoChamado(chamadoId)
                    if (respostaPg.isSuccessful) pagamento = respostaPg.body()
                }
                var avaliacao: AvaliacaoResponse? = null
                if (c.statusId == 4L) {
                    val respostaAv = RetrofitClient.api.avaliacaoDoChamado(chamadoId)
                    if (respostaAv.isSuccessful) avaliacao = respostaAv.body()
                }

                val meu = ehMeu(c, meuId)
                val emAndamento = c.statusId == 2L || c.statusId == 3L || c.statusId == 6L

                mostrarCabecalhoChamado(c)
                mostrarCodigoTecnico(c, meu)
                mostrarAdicional(c, souTecnico = true)
                configurarDecisaoAdicional(c, meu)
                mostrarCliente(c)
                mostrarLocal(c, mostrarRota = meu && emAndamento) { irAteOLocal(c) }
                findViewById<View>(R.id.btnPedirAdicional).visibility =
                    if (meu && (c.statusId == 2L || c.statusId == 3L) && c.valorAdicional == null) View.VISIBLE else View.GONE
                mostrarPagamento(pagamento)
                mostrarHistorico(c, historico, souTecnico = true)
                mostrarAvaliacao(avaliacao, "AVALIAÇÃO DO CLIENTE")
                mostrarAcoes(c, meuId)
                conteudo.visibility = View.VISIBLE
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor. Puxe para baixo para tentar de novo.")
            } finally {
                swipe.isRefreshing = false
            }
        }
    }

    private fun mostrarCliente(c: ChamadoResponse) {
        val nome = c.usuarioNome ?: "Cliente"
        findViewById<TextView>(R.id.tvIniciaisTecnico).text = iniciais(nome)
        findViewById<TextView>(R.id.tvNomeTecnico).text = nome

        val partes = listOfNotNull(
            c.usuarioTelefone?.takeIf { it.isNotBlank() }?.let { formatarTelefone(it) },
            c.usuarioEndereco?.takeIf { it.isNotBlank() }
        )
        findViewById<TextView>(R.id.tvInfoTecnico).text =
            if (partes.isEmpty()) "Cliente · sem telefone cadastrado" else partes.joinToString("\n")

        val card = findViewById<View>(R.id.cardPessoa)
        val telefone = c.usuarioTelefone?.filter { it.isDigit() }
        if (!telefone.isNullOrEmpty()) {
            card.setOnClickListener {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telefone")))
            }
        } else {
            card.setOnClickListener(null)
            card.isClickable = false
        }
    }

    private fun ehMeu(c: ChamadoResponse, meuId: Long?): Boolean =
        c.tecnicoId != null && meuId != null && c.tecnicoId == meuId

    private fun mostrarAcoes(c: ChamadoResponse, meuId: Long?) {
        when {
            c.statusId == 1L && c.tecnicoId == null -> {
                barraAcoes.visibility = View.VISIBLE
                btnSecundario.visibility = View.GONE
                btnPrincipal.text = "ASSUMIR CHAMADO"
            }
            (c.statusId == 2L || c.statusId == 3L) && ehMeu(c, meuId) &&
                c.statusAdicional == "recusado" && c.decisaoAdicional == null -> {
                barraAcoes.visibility = View.VISIBLE
                btnSecundario.visibility = View.GONE
                btnPrincipal.text = "RESPONDER"
            }
            (c.statusId == 2L || c.statusId == 3L) && ehMeu(c, meuId) -> {
                barraAcoes.visibility = View.VISIBLE
                btnSecundario.visibility = View.VISIBLE
                btnPrincipal.text = "FINALIZAR"
            }
            c.statusId == 6L && ehMeu(c, meuId) -> {
                barraAcoes.visibility = View.VISIBLE
                btnSecundario.visibility = View.GONE
                btnPrincipal.text = "RESPONDER"
            }
            else -> barraAcoes.visibility = View.GONE
        }
    }

    private fun acaoPrincipal() {
        val c = chamado ?: return
        when {
            c.statusId == 1L && c.tecnicoId == null -> comLocalizacao { confirmarAssumir() }
            btnPrincipal.text.toString() == "RESPONDER" -> abrirResposta()
            else -> abrirFinalizar(direto = c.codigoPendente == true)
        }
    }

    private fun abrirFinalizar(direto: Boolean) {
        val c = chamado ?: return
        val intent = Intent(this, FinalizarActivity::class.java)
        intent.putExtra(FinalizarActivity.EXTRA_ID, c.id)
        intent.putExtra(FinalizarActivity.EXTRA_TITULO, c.titulo)
        intent.putExtra(FinalizarActivity.EXTRA_CLIENTE, c.usuarioNome)
        intent.putExtra(FinalizarActivity.EXTRA_ATENDIMENTO, c.dataAtendimento)
        intent.putExtra(FinalizarActivity.EXTRA_DIRETO_NO_CODIGO, direto)
        startActivity(intent)
    }

    private fun comLocalizacao(acao: () -> Unit) {
        if (!temPermissaoLocalizacao(this)) {
            depoisDaPermissao = { comLocalizacao(acao) }
            pedirPermissao.launch(PERMISSOES_LOCALIZACAO)
            return
        }
        if (!localizacaoLigada(this)) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Ligue a localização")
                .setMessage("Para atender chamados, a localização do celular precisa estar ligada.")
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Ligar") { _, _ -> abrirConfiguracoesLocalizacao(this) }
                .show()
            return
        }
        acao()
    }

    private fun irAteOLocal(c: ChamadoResponse) {
        val lat = c.latitude ?: return
        val lng = c.longitude ?: return
        comLocalizacao { abrirRotaNoMaps(this, lat, lng) }
    }

    private fun mostrarCodigoTecnico(c: ChamadoResponse, meu: Boolean) {
        val card = findViewById<View>(R.id.cardCodigo)
        if (!meu || c.codigoPendente != true) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        findViewById<TextView>(R.id.tvCodigo).text = "• • • • • •"
        val ate = lerData(c.codigoExpiraEm)?.let { " (válido até " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(it) + ")" } ?: ""
        findViewById<TextView>(R.id.tvCodigoInfo).text =
            "O código apareceu no app do cliente$ate. Peça para ele te falar e digite para concluir."
        findViewById<View>(R.id.btnCodigo).visibility = View.VISIBLE
    }

    private fun pedirAdicional() {
        val visual = layoutInflater.inflate(R.layout.dialog_adicional, null)
        val etValor = visual.findViewById<TextInputEditText>(R.id.etValorAdicional)
        val etMotivo = visual.findViewById<TextInputEditText>(R.id.etMotivoAdicional)
        val lerValor = etValor.aplicarMascaraDinheiro()

        MaterialAlertDialogBuilder(this)
            .setTitle("Pedir valor adicional")
            .setView(visual)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar ao cliente") { _, _ ->
                val valor = lerValor()
                val motivo = etMotivo.text.toString().trim()
                when {
                    valor < 1.0 -> mostrarMensagem("Informe um valor de pelo menos R$ 1,00.")
                    motivo.length < 10 -> mostrarMensagem("Explique o motivo (mínimo 10 caracteres).")
                    else -> enviarAdicional(valor, motivo)
                }
            }
            .show()
    }

    private fun enviarAdicional(valor: Double, motivo: String) {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.pedirAdicional(chamadoId, AdicionalRequest(valor, motivo))
                if (resposta.isSuccessful) {
                    mostrarMensagem("Pedido enviado. O atendimento fica pausado até o cliente responder.")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível pedir o adicional."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun configurarDecisaoAdicional(c: ChamadoResponse, meu: Boolean) {
        val acoes = findViewById<View>(R.id.acoesAdicional)
        val precisaDecidir = meu && c.statusAdicional == "recusado" && c.decisaoAdicional == null &&
            (c.statusId == 2L || c.statusId == 3L)
        if (!precisaDecidir) {
            acoes.visibility = View.GONE
            return
        }
        acoes.visibility = View.VISIBLE
        val btnSec = findViewById<MaterialButton>(R.id.btnAdicionalSecundario)
        val btnPri = findViewById<MaterialButton>(R.id.btnAdicionalPrincipal)
        btnSec.visibility = View.VISIBLE
        btnSec.text = "CANCELAR CHAMADO"
        btnPri.text = "CONTINUAR"
        btnPri.setOnClickListener { decidir("continuar") }
        btnSec.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Cancelar o chamado?")
                .setMessage("O atendimento será encerrado e o cliente recebe o estorno de tudo o que pagou. Essa ação não pode ser desfeita.")
                .setNegativeButton("Voltar", null)
                .setPositiveButton("Cancelar chamado") { _, _ -> decidir("cancelar") }
                .show()
        }
    }

    private fun decidir(decisao: String) {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.decidirAdicional(chamadoId, AdicionalDecisaoRequest(decisao))
                if (resposta.isSuccessful) {
                    mostrarMensagem(if (decisao == "continuar") "Ok, siga pelo valor original." else "Chamado cancelado e valor estornado ao cliente.")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível registrar a decisão."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun confirmarAssumir() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Assumir este chamado?")
            .setMessage("Ele sai da fila e passa a ser sua responsabilidade. O cliente verá seu nome.")
            .setNegativeButton("Voltar", null)
            .setPositiveButton("Assumir") { _, _ -> assumir() }
            .show()
    }

    private fun assumir() {
        btnPrincipal.isEnabled = false
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.assumir(chamadoId)
                if (resposta.isSuccessful) {
                    mostrarMensagem("Chamado assumido. Bom atendimento!")
                    carregar()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível assumir o chamado."))
                    carregar()
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                btnPrincipal.isEnabled = true
            }
        }
    }

    private fun abrirResposta() {
        val visual = layoutInflater.inflate(R.layout.dialog_mensagem, null)
        val etMensagem = visual.findViewById<TextInputEditText>(R.id.etMensagem)
        val cbAguardar = visual.findViewById<MaterialCheckBox>(R.id.cbAguardar)
        etMensagem.hint = "Escreva uma mensagem para o cliente…"
        cbAguardar.visibility = if (chamado?.statusId == 2L) View.VISIBLE else View.GONE

        MaterialAlertDialogBuilder(this)
            .setTitle("Responder ao cliente")
            .setView(visual)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Enviar") { _, _ ->
                val texto = etMensagem.text.toString().trim()
                if (texto.isEmpty()) mostrarMensagem("Escreva uma mensagem antes de enviar.")
                else enviarMensagem(texto, cbAguardar.isChecked && cbAguardar.visibility == View.VISIBLE)
            }
            .show()
    }

    private fun enviarMensagem(texto: String, aguardar: Boolean) {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.enviarMensagem(chamadoId, MensagemRequest(texto))
                if (!resposta.isSuccessful) {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível enviar a mensagem."))
                    return@launch
                }
                if (aguardar) {
                    val r = RetrofitClient.api.aguardarUsuario(chamadoId)
                    if (!r.isSuccessful) mostrarMensagem(mensagemErro(r, "Mensagem enviada, mas o status não mudou."))
                    else mostrarMensagem("Mensagem enviada. Aguardando o cliente.")
                } else {
                    mostrarMensagem("Mensagem enviada.")
                }
                carregar()
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
        }
    }

    private fun formatarTelefone(bruto: String): String {
        val d = bruto.filter { it.isDigit() }
        return when (d.length) {
            11 -> "(${d.take(2)}) ${d.substring(2, 7)}-${d.drop(7)}"
            10 -> "(${d.take(2)}) ${d.substring(2, 6)}-${d.drop(6)}"
            else -> bruto
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
