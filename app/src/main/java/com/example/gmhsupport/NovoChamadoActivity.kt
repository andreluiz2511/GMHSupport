package com.example.gmhsupport

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

class NovoChamadoActivity : AppCompatActivity() {

    private var categorias: List<CategoriaResponse> = emptyList()
    private var subcategoriaId: Long? = null

    private var prioridade = "media"

    private var latitude: Double? = null
    private var longitude: Double? = null
    private var preenchendoEndereco = false

    private var orcamento: OrcamentoResponse? = null
    private var jobOrcamento: Job? = null
    private var enviando = false

    private var forma = "pix"

    private lateinit var tilTitulo: TextInputLayout
    private lateinit var tilDescricao: TextInputLayout
    private lateinit var tilEndereco: TextInputLayout
    private lateinit var etTitulo: TextInputEditText
    private lateinit var etDescricao: TextInputEditText
    private lateinit var etEndereco: TextInputEditText
    private lateinit var etComplemento: TextInputEditText
    private lateinit var tvLocalInfo: TextView
    private lateinit var chipsCategoria: ChipGroup
    private lateinit var chipsSubcategoria: ChipGroup
    private lateinit var btnUsarLocalizacao: MaterialButton
    private lateinit var btnAbrir: MaterialButton

    private val pedirPermissao = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) usarMinhaLocalizacao()
        else mostrarMensagem("Sem a permissão de localização, digite o endereço do atendimento.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_novo_chamado)

        tilTitulo = findViewById(R.id.tilTitulo)
        tilDescricao = findViewById(R.id.tilDescricao)
        tilEndereco = findViewById(R.id.tilEndereco)
        etTitulo = findViewById(R.id.etTitulo)
        etDescricao = findViewById(R.id.etDescricao)
        etEndereco = findViewById(R.id.etEndereco)
        etComplemento = findViewById(R.id.etComplemento)
        tvLocalInfo = findViewById(R.id.tvLocalInfo)
        chipsCategoria = findViewById(R.id.chipsCategoria)
        chipsSubcategoria = findViewById(R.id.chipsSubcategoria)
        btnUsarLocalizacao = findViewById(R.id.btnUsarLocalizacao)
        btnAbrir = findViewById(R.id.btnAbrir)

        rotuloObrigatorio(R.id.lblTitulo, "Título")
        rotuloObrigatorio(R.id.lblCategoria, "Categoria")
        rotuloObrigatorio(R.id.lblSubcategoria, "Qual é o problema?")
        rotuloObrigatorio(R.id.lblPrioridade, "Prioridade")
        rotuloObrigatorio(R.id.lblDescricao, "Descrição")
        rotuloObrigatorio(R.id.lblLocal, "Local do atendimento")
        rotuloObrigatorio(R.id.lblPagamento, "Forma de pagamento")

        chipsCategoria.setOnCheckedStateChangeListener { grupo, ids ->
            val id = ids.firstOrNull()?.let { grupo.findViewById<View>(it)?.tag as? Long }
            mostrarSubcategorias(categorias.firstOrNull { it.id == id })
        }
        chipsSubcategoria.setOnCheckedStateChangeListener { grupo, ids ->
            subcategoriaId = ids.firstOrNull()?.let { grupo.findViewById<View>(it)?.tag as? Long }
            atualizarOrcamento()
        }

        btnUsarLocalizacao.setOnClickListener { usarMinhaLocalizacao() }
        tilEndereco.setEndIconOnClickListener { buscarEnderecoDigitado() }
        etEndereco.setOnEditorActionListener { _, acao, _ ->
            if (acao == EditorInfo.IME_ACTION_SEARCH) { buscarEnderecoDigitado(); true } else false
        }
        etEndereco.doAfterTextChanged {
            if (!preenchendoEndereco && latitude != null) {
                latitude = null
                longitude = null
                infoLocal("Toque no ✓ para confirmar o novo endereço", "#80FFFFFF")
                atualizarOrcamento()
            }
        }

        findViewById<View>(R.id.cardFormaPagamento).setOnClickListener { escolherFormaPagamento() }

        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }

        findViewById<View>(R.id.cardBaixa).setOnClickListener { selecionarPrioridade("baixa") }
        findViewById<View>(R.id.cardMedia).setOnClickListener { selecionarPrioridade("media") }
        findViewById<View>(R.id.cardAlta).setOnClickListener { selecionarPrioridade("alta") }
        findViewById<View>(R.id.cardCritica).setOnClickListener { selecionarPrioridade("urgente") }
        selecionarPrioridade("media")

        btnAbrir.setOnClickListener { abrirChamado() }

        carregarCategorias()
        mostrarFormaPagamento()
    }

    private fun rotuloObrigatorio(id: Int, texto: String) {
        findViewById<TextView>(id).text = HtmlCompat.fromHtml(
            "$texto<font color='#B3D47F7F'>*</font>",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
    }

    private fun carregarCategorias() {
        val progresso = findViewById<ProgressBar>(R.id.progressoCategorias)
        progresso.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.categoriasCompletas()
                val lista = resposta.body()
                if (resposta.isSuccessful && lista != null) {
                    categorias = lista
                    chipsCategoria.removeAllViews()
                    for (categoria in lista) {
                        val chip = criarChip(this@NovoChamadoActivity, categoria.nome)
                        chip.id = View.generateViewId()
                        chip.tag = categoria.id
                        chipsCategoria.addView(chip)
                    }
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível carregar as categorias."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                progresso.visibility = View.GONE
            }
        }
    }

    private fun mostrarSubcategorias(categoria: CategoriaResponse?) {
        val painel = findViewById<View>(R.id.painelSubcategoria)
        chipsSubcategoria.removeAllViews()
        subcategoriaId = null
        if (categoria == null) {
            painel.visibility = View.GONE
            atualizarOrcamento()
            return
        }
        painel.visibility = View.VISIBLE
        for (sub in categoria.subcategorias.orEmpty()) {
            val chip = criarChip(this, "${sub.nome} · ${dinheiro(sub.valorBase)}")
            chip.id = View.generateViewId()
            chip.tag = sub.id
            chipsSubcategoria.addView(chip)
        }
        atualizarOrcamento()
    }

    private fun selecionarPrioridade(valor: String) {
        prioridade = valor

        val cards = listOf(
            Triple("baixa", R.id.cardBaixa, Pair(R.id.imgBaixa, R.id.txtBaixa)),
            Triple("media", R.id.cardMedia, Pair(R.id.imgMedia, R.id.txtMedia)),
            Triple("alta", R.id.cardAlta, Pair(R.id.imgAlta, R.id.txtAlta)),
            Triple("urgente", R.id.cardCritica, Pair(R.id.imgCritica, R.id.txtCritica))
        )

        for ((chave, cardId, ids) in cards) {
            val card = findViewById<LinearLayout>(cardId)
            val icone = findViewById<ImageView>(ids.first)
            val texto = findViewById<TextView>(ids.second)
            val selecionado = chave == valor
            val vermelho = Color.parseColor("#D47F7F")

            if (selecionado) {
                card.background = GradientDrawable().apply { setColor(Color.parseColor("#5980A6")) }
                texto.setTextColor(Color.parseColor("#0E1113"))
                ImageViewCompat.setImageTintList(icone, ColorStateList.valueOf(Color.parseColor("#0E1113")))
                icone.alpha = 1f
            } else {
                card.background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0E1113"))
                    setStroke(dp(1), Color.parseColor("#66FFFFFF"))
                }
                val cor = if (chave == "urgente") vermelho else Color.parseColor("#80FFFFFF")
                texto.setTextColor(cor)
                ImageViewCompat.setImageTintList(icone, ColorStateList.valueOf(if (chave == "urgente") vermelho else Color.WHITE))
                icone.alpha = if (chave == "urgente") 1f else 0.5f
            }
        }

        val nome = when (valor) {
            "baixa" -> "Baixa"
            "media" -> "Média"
            "alta" -> "Alta"
            else -> "Crítica"
        }
        findViewById<TextView>(R.id.tvPrazoInfo).text = "$nome: solução em até ${prazoHoras(valor)} h."
        atualizarOrcamento()
    }

    private fun usarMinhaLocalizacao() {
        if (!temPermissaoLocalizacao(this)) {
            pedirPermissao.launch(PERMISSOES_LOCALIZACAO)
            return
        }
        if (!localizacaoLigada(this)) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Localização desligada")
                .setMessage("Ligue a localização do celular para usar o GPS, ou digite o endereço do atendimento.")
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Ligar") { _, _ -> abrirConfiguracoesLocalizacao(this) }
                .show()
            return
        }

        btnUsarLocalizacao.isEnabled = false
        btnUsarLocalizacao.text = "BUSCANDO LOCALIZAÇÃO..."
        lifecycleScope.launch {
            val local = localizacaoAtual(this@NovoChamadoActivity)
            if (local == null) {
                mostrarMensagem("Não foi possível obter a localização. Tente de novo ou digite o endereço.")
            } else {
                val endereco = enderecoDe(this@NovoChamadoActivity, local.latitude, local.longitude)
                    ?: "Localização atual (%.5f, %.5f)".format(local.latitude, local.longitude)
                preencherEndereco(endereco)
                confirmarLocal(local.latitude, local.longitude)
            }
            btnUsarLocalizacao.isEnabled = true
            btnUsarLocalizacao.text = "USAR MINHA LOCALIZAÇÃO"
        }
    }

    private fun buscarEnderecoDigitado() {
        val texto = etEndereco.text.toString().trim()
        tilEndereco.error = null
        if (texto.length < 5) {
            tilEndereco.error = "Digite a rua, o número e a cidade"
            return
        }
        infoLocal("Procurando o endereço...", "#80FFFFFF")
        lifecycleScope.launch {
            val coordenadas = coordenadasDe(this@NovoChamadoActivity, texto)
            if (coordenadas == null) {
                infoLocal("Endereço não encontrado. Confira a rua, o número e a cidade.", "#D47F7F")
            } else {
                confirmarLocal(coordenadas.first, coordenadas.second)
            }
        }
    }

    private fun preencherEndereco(texto: String) {
        preenchendoEndereco = true
        etEndereco.setText(texto)
        preenchendoEndereco = false
    }

    private fun confirmarLocal(lat: Double, lng: Double) {
        latitude = lat
        longitude = lng
        infoLocal("✓ Local confirmado", "#74B58E")
        atualizarOrcamento()
    }

    private fun infoLocal(texto: String, corHex: String) {
        tvLocalInfo.text = texto
        tvLocalInfo.setTextColor(Color.parseColor(corHex))
    }

    private fun atualizarOrcamento() {
        jobOrcamento?.cancel()
        val sub = subcategoriaId
        val lat = latitude
        val lng = longitude
        if (sub == null || lat == null || lng == null) {
            orcamento = null
            mostrarResumo()
            return
        }
        jobOrcamento = lifecycleScope.launch {
            delay(250)
            try {
                val resposta = RetrofitClient.api.orcamento(sub, prioridade, lat, lng)
                orcamento = if (resposta.isSuccessful) resposta.body() else null
                if (!resposta.isSuccessful) mostrarMensagem(mensagemErro(resposta, "Não foi possível calcular o valor."))
            } catch (e: IOException) {
                orcamento = null
                mostrarMensagem("Sem conexão com o servidor.")
            }
            mostrarResumo()
        }
    }

    private fun mostrarResumo() {
        val card = findViewById<View>(R.id.cardResumoValor)
        val o = orcamento
        if (o == null) {
            card.visibility = View.GONE
            atualizarBotao()
            return
        }
        card.visibility = View.VISIBLE

        val linhaAcrescimo = findViewById<View>(R.id.tvLinhaAcrescimo).parent as View
        val linhaDeslocamento = findViewById<View>(R.id.linhaDeslocamento)
        findViewById<TextView>(R.id.tvLinhaBase).text = "Serviço: ${o.subcategoriaNome ?: ""}"
        findViewById<TextView>(R.id.tvValorBase).text = dinheiro(o.valorBase)

        if (o.valorFixo) {
            linhaAcrescimo.visibility = View.GONE
            linhaDeslocamento.visibility = View.GONE
        } else {
            linhaAcrescimo.visibility = View.VISIBLE
            linhaDeslocamento.visibility = View.VISIBLE
            findViewById<TextView>(R.id.tvLinhaAcrescimo).text =
                "Prioridade ${nomePrioridade(prioridade).lowercase()} (+${o.acrescimoPercentual}%)"
            findViewById<TextView>(R.id.tvValorAcrescimo).text = dinheiro(o.valorServico - o.valorBase)
            findViewById<TextView>(R.id.tvLinhaDeslocamento).text =
                "Deslocamento: ${kmTexto(o.distanciaKm)} (${o.kmGratis.toInt()} km grátis)"
            findViewById<TextView>(R.id.tvValorDeslocamento).text = dinheiro(o.valorDeslocamento)
        }
        findViewById<TextView>(R.id.tvValorTotal).text = dinheiro(o.total)

        val aviso = findViewById<TextView>(R.id.tvAvisoArea)
        if (o.dentroDaArea) {
            aviso.visibility = View.GONE
            infoLocal("✓ Local confirmado · ${kmTexto(o.distanciaKm)} do SENAC Jurubatuba", "#74B58E")
        } else {
            aviso.visibility = View.VISIBLE
            aviso.text = "Fora da área de atendimento: o local fica a ${kmTexto(o.distanciaKm)} e atendemos até " +
                "${o.distanciaMaximaKm.toInt()} km do SENAC Jurubatuba."
            infoLocal("Local fora da área de atendimento", "#D47F7F")
        }

        atualizarBotao()
    }

    private fun atualizarBotao() {
        if (enviando) return
        val o = orcamento
        btnAbrir.text = when {
            o == null -> "ABRIR CHAMADO"
            forma == "pix" -> "ABRIR E PAGAR COM PIX · ${dinheiro(o.total)}"
            else -> "ABRIR E PAGAR COM CARTÃO · ${dinheiro(o.total)}"
        }
    }

    private fun escolherFormaPagamento() {
        val opcoes = arrayOf("Pix", "Cartão de crédito ou débito")
        MaterialAlertDialogBuilder(this)
            .setTitle("Forma de pagamento")
            .setSingleChoiceItems(opcoes, if (forma == "pix") 0 else 1) { dialogo, i ->
                forma = if (i == 0) "pix" else "cartao"
                mostrarFormaPagamento()
                dialogo.dismiss()
            }
            .show()
    }

    private fun mostrarFormaPagamento() {
        val img = findViewById<ImageView>(R.id.imgFormaPagamento)
        val titulo = findViewById<TextView>(R.id.tvFormaTitulo)
        val info = findViewById<TextView>(R.id.tvFormaInfo)

        if (forma == "pix") {
            img.setImageResource(R.drawable.ic_pix)
            titulo.text = "Pix"
            info.text = "QR code e copia e cola depois de abrir o chamado"
        } else {
            img.setImageResource(R.drawable.ic_cartao)
            titulo.text = "Cartão de crédito ou débito"
            info.text = "Na página do Mercado Pago · crédito em até 6x"
        }
        ImageViewCompat.setImageTintList(img, ColorStateList.valueOf(Color.parseColor("#94BCE3")))
        mostrarResumo()
    }

    private fun abrirChamado() {
        val titulo = etTitulo.text.toString().trim()
        val descricao = etDescricao.text.toString().trim()
        val endereco = etEndereco.text.toString().trim()
        val complemento = etComplemento.text.toString().trim()

        tilTitulo.error = null
        tilDescricao.error = null
        tilEndereco.error = null

        val sub = subcategoriaId
        val lat = latitude
        val lng = longitude
        val o = orcamento

        if (titulo.length < 3) { tilTitulo.error = "Informe um título (mínimo 3 letras)"; return }
        if (chipsCategoria.checkedChipId == View.NO_ID) { mostrarMensagem("Escolha uma categoria."); return }
        if (sub == null) { mostrarMensagem("Escolha qual é o problema."); return }
        if (descricao.length < 10) { tilDescricao.error = "Descreva o problema (mínimo 10 letras)"; return }
        if (lat == null || lng == null || endereco.isEmpty()) {
            tilEndereco.error = "Use a sua localização ou digite o endereço e toque no ✓"
            return
        }
        if (o != null && !o.dentroDaArea) { mostrarMensagem("O local está fora da área de atendimento."); return }

        mostrarCarregando(true)

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.abrirChamado(
                    ChamadoCreateRequest(
                        subcategoriaId = sub,
                        titulo = titulo,
                        descricao = descricao,
                        prioridade = prioridade,
                        latitude = lat,
                        longitude = lng,
                        enderecoAtendimento = endereco,
                        complemento = complemento.ifEmpty { null },
                        formaPagamento = forma
                    )
                )
                val chamado = resposta.body()
                if (resposta.isSuccessful && chamado != null) {
                    val criado = Intent(this@NovoChamadoActivity, ChamadoCriadoActivity::class.java)
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_ID, chamado.id)
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_TITULO, chamado.titulo)
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_CATEGORIA,
                        listOfNotNull(chamado.categoriaNome, chamado.subcategoriaNome).joinToString(" · "))
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_PRIORIDADE, chamado.prioridade)
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_ABERTURA, chamado.dataAbertura)
                    criado.putExtra(ChamadoCriadoActivity.EXTRA_PAGAMENTO, textoPagamento(chamado))

                    val pagar = Intent(this@NovoChamadoActivity, PagamentoActivity::class.java)
                    pagar.putExtra(PagamentoActivity.EXTRA_ID, chamado.id)
                    pagar.putExtra(PagamentoActivity.EXTRA_TITULO, chamado.titulo)
                    pagar.putExtra(PagamentoActivity.EXTRA_DEPOIS, criado)
                    pagar.putExtra(PagamentoActivity.EXTRA_ABRIR_CHECKOUT, forma == "cartao")
                    startActivity(pagar)
                    finish()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível abrir o chamado (código ${resposta.code()})."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor. Tente novamente.")
            } finally {
                mostrarCarregando(false)
            }
        }
    }

    private fun textoPagamento(c: ChamadoResponse): String =
        (if (forma == "pix") "Pix" else "Cartão (Mercado Pago)") + " · ${dinheiro(c.valor)}"

    private fun mostrarCarregando(carregando: Boolean) {
        enviando = carregando
        btnAbrir.isEnabled = !carregando
        if (carregando) btnAbrir.text = "ABRINDO..." else atualizarBotao()
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
