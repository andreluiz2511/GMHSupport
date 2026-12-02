package com.example.gmhsupport

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToLong

class AdminActivity : AppCompatActivity() {

    private enum class Aba { TECNICOS, REPASSES, PRECOS }

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var lista: LinearLayout
    private lateinit var tvVazio: TextView
    private lateinit var chipsFiltro: ChipGroup
    private lateinit var btnNovoPreco: MaterialButton

    private var aba = Aba.TECNICOS
    private var filtroTecnicos: String? = "pendente"
    private var filtroRepasses = "liberado"
    private var categorias: List<CategoriaResponse> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_admin)

        swipe = findViewById(R.id.swipe)
        lista = findViewById(R.id.lista)
        tvVazio = findViewById(R.id.tvVazio)
        chipsFiltro = findViewById(R.id.chipsFiltro)
        btnNovoPreco = findViewById(R.id.btnNovoPreco)

        findViewById<TextView>(R.id.tvNomeAdmin).text = Sessao.nome.ifBlank { "Administrador" }
        findViewById<View>(R.id.btnSair).setOnClickListener { sair() }
        btnNovoPreco.setOnClickListener { editarPreco(null) }
        swipe.setOnRefreshListener { carregarTudo() }

        findViewById<TabLayout>(R.id.abas).addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                aba = Aba.values()[tab.position]
                montarFiltros()
                carregarLista()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) { carregarLista() }
        })

        montarFiltros()
    }

    override fun onResume() {
        super.onResume()
        carregarTudo()
    }

    private fun carregarTudo() {
        carregarResumo()
        carregarLista()
    }

    private fun carregarResumo() {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.adminResumo()
                val r = resposta.body() ?: return@launch
                findViewById<TextView>(R.id.tvPendentes).text = (r.tecnicosPendentes ?: 0).toString()
                findViewById<TextView>(R.id.tvAPagar).text = dinheiro(r.totalAPagar)
                findViewById<TextView>(R.id.tvRepassado).text = dinheiro(r.totalRepassado)
                r.nome?.let { findViewById<TextView>(R.id.tvNomeAdmin).text = it }
            } catch (e: IOException) {
            }
        }
    }

    private fun montarFiltros() {
        chipsFiltro.removeAllViews()
        btnNovoPreco.visibility = if (aba == Aba.PRECOS) View.VISIBLE else View.GONE
        val opcoes: List<Pair<String, String?>> = when (aba) {
            Aba.TECNICOS -> listOf("Em análise" to "pendente", "Aprovados" to "aprovado", "Recusados" to "recusado", "Todos" to null)
            Aba.REPASSES -> listOf("A pagar" to "liberado", "Pagos" to "pago")
            Aba.PRECOS -> emptyList()
        }
        chipsFiltro.visibility = if (opcoes.isEmpty()) View.GONE else View.VISIBLE
        val atual = if (aba == Aba.TECNICOS) filtroTecnicos else filtroRepasses
        opcoes.forEach { (texto, valor) ->
            val chip = criarChip(this, texto)
            chip.id = View.generateViewId()
            chip.isChecked = valor == atual
            chip.setOnClickListener {
                if (aba == Aba.TECNICOS) filtroTecnicos = valor else filtroRepasses = valor ?: "liberado"
                carregarLista()
            }
            chipsFiltro.addView(chip)
        }
    }

    private fun carregarLista() {
        swipe.isRefreshing = true
        val abaPedida = aba
        lifecycleScope.launch {
            try {
                when (abaPedida) {
                    Aba.TECNICOS -> {
                        val r = RetrofitClient.api.adminTecnicos(filtroTecnicos)
                        if (aba == abaPedida) {
                            if (r.isSuccessful) mostrarTecnicos(r.body().orEmpty()) else erroLista(r)
                        }
                    }
                    Aba.REPASSES -> {
                        val r = RetrofitClient.api.adminRepasses(filtroRepasses)
                        if (aba == abaPedida) {
                            if (r.isSuccessful) mostrarRepasses(r.body().orEmpty()) else erroLista(r)
                        }
                    }
                    Aba.PRECOS -> {
                        if (categorias.isEmpty()) {
                            categorias = RetrofitClient.api.categoriasCompletas().body().orEmpty()
                        }
                        val r = RetrofitClient.api.adminSubcategorias()
                        if (aba == abaPedida) {
                            if (r.isSuccessful) mostrarPrecos(r.body().orEmpty()) else erroLista(r)
                        }
                    }
                }
            } catch (e: IOException) {
                limpar("Sem conexão com o servidor. Puxe para tentar de novo.")
            } finally {
                swipe.isRefreshing = false
            }
        }
    }

    private fun erroLista(resposta: retrofit2.Response<*>) {
        limpar(mensagemErro(resposta, "Não foi possível carregar (código ${resposta.code()})."))
    }

    private fun limpar(vazio: String?) {
        lista.removeAllViews()
        tvVazio.text = vazio ?: ""
        tvVazio.visibility = if (vazio != null) View.VISIBLE else View.GONE
    }

    private fun novaLinha(): View = LayoutInflater.from(this).inflate(R.layout.item_admin, lista, false)

    private fun preencher(
        linha: View, topo: String, titulo: String, info: String,
        etiqueta: String? = null, corEtiqueta: String? = null, valor: String? = null, destaque: Boolean = false
    ) {
        linha.findViewById<TextView>(R.id.tvTopo).text = topo
        linha.findViewById<TextView>(R.id.tvTitulo).text = titulo
        linha.findViewById<TextView>(R.id.tvInfo).text = info
        linha.findViewById<TextView>(R.id.tvValor).apply {
            text = valor ?: ""
            visibility = if (valor != null) View.VISIBLE else View.GONE
        }
        val tvEtiqueta = linha.findViewById<TextView>(R.id.tvEtiqueta)
        if (etiqueta != null && corEtiqueta != null) {
            val cor = Color.parseColor(corEtiqueta)
            tvEtiqueta.text = etiqueta
            tvEtiqueta.setTextColor(cor)
            tvEtiqueta.background = fundoEtiqueta(this, cor)
            tvEtiqueta.visibility = View.VISIBLE
        } else {
            tvEtiqueta.visibility = View.GONE
        }
        linha.findViewById<View>(R.id.faixa).visibility = if (destaque) View.VISIBLE else View.INVISIBLE
    }

    private fun mostrarTecnicos(tecnicos: List<TecnicoAdminResponse>) {
        val vazio = when {
            tecnicos.isNotEmpty() -> null
            filtroTecnicos == "pendente" -> "Nenhum cadastro esperando análise."
            else -> "Nenhum técnico aqui."
        }
        limpar(vazio)
        tecnicos.forEach { t ->
            val linha = novaLinha()
            val (etiqueta, cor) = etiquetaCadastro(t.statusCadastro)
            preencher(
                linha,
                topo = "CADASTRO ${dataCurta(lerData(t.dataCadastro)).uppercase()}",
                titulo = t.nome,
                info = listOfNotNull(t.especialidade, t.idade?.let { "$it anos" },
                    if (t.temDocumento == true) "certidão enviada" else "sem certidão").joinToString(" · "),
                etiqueta = etiqueta, corEtiqueta = cor,
                destaque = t.statusCadastro == "pendente"
            )
            linha.setOnClickListener { abrirTecnico(t) }
            lista.addView(linha)
        }
    }

    private fun etiquetaCadastro(status: String?): Pair<String, String> = when (status) {
        "aprovado" -> "Aprovado" to "#74B58E"
        "recusado" -> "Recusado" to "#D47F7F"
        else -> "Em análise" to "#DDA15E"
    }

    private fun abrirTecnico(t: TecnicoAdminResponse) {
        val visual = LayoutInflater.from(this).inflate(R.layout.dialog_admin_tecnico, null)
        val (etiqueta, cor) = etiquetaCadastro(t.statusCadastro)
        visual.findViewById<TextView>(R.id.tvStatus).apply {
            text = etiqueta.uppercase()
            setTextColor(Color.parseColor(cor))
            background = fundoEtiqueta(this@AdminActivity, Color.parseColor(cor))
        }
        val dados = visual.findViewById<LinearLayout>(R.id.dados)
        linhaDado(dados, "E-mail", t.email)
        linhaDado(dados, "CPF", formatarCpf(t.cpf))
        linhaDado(dados, "Nascimento", "${formatarData(t.dataNascimento)}${t.idade?.let { " ($it anos)" } ?: ""}")
        linhaDado(dados, "Celular", t.telefone)
        linhaDado(dados, "Especialidades", t.especialidade)
        linhaDado(dados, "Chave Pix", t.chavePix)
        linhaDado(dados, "Termos aceitos", dataCurta(lerData(t.termosAceitosEm)))
        if (t.temDocumento == true) {
            linhaDado(dados, "Certidão", "${t.documentoNome} · ${tamanhoTexto(t.documentoTamanho ?: 0L)}")
        }
        if (t.statusCadastro == "recusado") linhaDado(dados, "Motivo da recusa", t.motivoRecusa)
        if (t.dataAnalise != null) linhaDado(dados, "Analisado", dataCurta(lerData(t.dataAnalise)))

        val btnCertidao = visual.findViewById<MaterialButton>(R.id.btnVerCertidao)
        btnCertidao.isEnabled = t.temDocumento == true
        btnCertidao.setOnClickListener { abrirCertidao(t, btnCertidao) }

        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(t.nome)
            .setView(visual)
            .setNeutralButton("Fechar", null)
        if (t.statusCadastro != "aprovado") {
            dialogo.setPositiveButton("Aprovar") { _, _ -> confirmarAprovacao(t) }
        }
        dialogo.setNegativeButton(if (t.statusCadastro == "recusado") "Editar motivo" else "Recusar") { _, _ -> recusar(t) }
        dialogo.show()
    }

    private fun linhaDado(pai: LinearLayout, rotulo: String, valor: String?) {
        if (valor.isNullOrBlank()) return
        val tv = TextView(this)
        tv.text = androidx.core.text.HtmlCompat.fromHtml(
            "<font color='#80FFFFFF'>$rotulo</font><br>${android.text.TextUtils.htmlEncode(valor)}",
            androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        tv.setTextColor(Color.WHITE)
        tv.textSize = 14f
        tv.setPadding(0, dp(6), 0, dp(2))
        tv.setTextIsSelectable(true)
        pai.addView(tv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun formatarCpf(cpf: String?): String? {
        val d = cpf?.filter { it.isDigit() } ?: return null
        if (d.length != 11) return cpf
        return "${d.substring(0, 3)}.${d.substring(3, 6)}.${d.substring(6, 9)}-${d.substring(9)}"
    }

    private fun formatarData(iso: String?): String {
        val p = iso?.take(10)?.split("-") ?: return ""
        return if (p.size == 3) "${p[2]}/${p[1]}/${p[0]}" else iso
    }

    private fun abrirCertidao(t: TecnicoAdminResponse, botao: MaterialButton) {
        botao.isEnabled = false
        botao.text = "BAIXANDO..."
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.adminDocumento(t.id)
                val corpo = resposta.body()
                if (!resposta.isSuccessful || corpo == null) {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível baixar a certidão."))
                    return@launch
                }
                val tipo = corpo.contentType()?.toString()?.substringBefore(";") ?: t.documentoTipo ?: "application/pdf"
                val extensao = when (tipo) {
                    "image/jpeg" -> ".jpg"
                    "image/png" -> ".png"
                    else -> ".pdf"
                }
                val arquivo = withContext(Dispatchers.IO) {
                    val pasta = File(cacheDir, "documentos").apply { mkdirs() }
                    File(pasta, "certidao_${t.id}$extensao").apply { writeBytes(corpo.bytes()) }
                }
                val uri = FileProvider.getUriForFile(this@AdminActivity, "$packageName.arquivos", arquivo)
                val abrir = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, tipo)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try {
                    startActivity(Intent.createChooser(abrir, "Abrir certidão"))
                } catch (e: ActivityNotFoundException) {
                    mostrarMensagem("Nenhum app para abrir este arquivo neste celular.")
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                botao.isEnabled = true
                botao.text = "VER CERTIDÃO"
            }
        }
    }

    private fun confirmarAprovacao(t: TecnicoAdminResponse) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Aprovar ${t.nome.substringBefore(" ")}?")
            .setMessage("Você conferiu a certidão de antecedentes e o CPF? Depois de aprovado, o técnico já pode assumir chamados.")
            .setNegativeButton("Voltar", null)
            .setPositiveButton("Aprovar") { _, _ ->
                acao("Técnico aprovado!") { RetrofitClient.api.adminAprovar(t.id) }
            }
            .show()
    }

    private fun recusar(t: TecnicoAdminResponse) {
        pedirTexto(
            titulo = "Recusar cadastro",
            explicacao = "O técnico vê este motivo no app e pode enviar uma nova certidão.",
            dica = "Ex.: certidão emitida há mais de 90 dias",
            inicial = t.motivoRecusa,
            minimo = 5,
            botao = "Recusar"
        ) { motivo ->
            acao("Cadastro recusado.") { RetrofitClient.api.adminRecusar(t.id, RecusarTecnicoRequest(motivo)) }
        }
    }

    private fun mostrarRepasses(repasses: List<RepasseResponse>) {
        limpar(if (repasses.isEmpty()) {
            if (filtroRepasses == "liberado") "Nenhum repasse a pagar." else "Nenhum repasse pago ainda."
        } else null)

        if (filtroRepasses == "pago") {
            repasses.sortedByDescending { it.dataPago }.forEach { r ->
                val linha = novaLinha()
                preencher(
                    linha,
                    topo = "PAGO ${dataCurta(lerData(r.dataPago)).uppercase()}",
                    titulo = "${r.tecnicoNome ?: "Técnico"} · #%03d".format(r.chamadoId ?: 0),
                    info = listOfNotNull(r.chamadoTitulo, r.observacao).joinToString(" · "),
                    etiqueta = "Pago", corEtiqueta = "#74B58E",
                    valor = dinheiro(r.valorRepasse)
                )
                lista.addView(linha)
            }
            return
        }

        repasses.groupBy { it.tecnicoId }.forEach { (tecnicoId, itens) ->
            val primeiro = itens.first()
            val total = itens.sumOf { it.valorRepasse ?: 0.0 }
            val linha = novaLinha()
            preencher(
                linha,
                topo = "${itens.size} ${if (itens.size == 1) "PAGAMENTO" else "PAGAMENTOS"} · PIX: ${primeiro.chavePix ?: "SEM CHAVE"}",
                titulo = primeiro.tecnicoNome ?: "Técnico",
                info = itens.joinToString(" · ") { "#%03d".format(it.chamadoId ?: 0) + if (it.tipo == "adicional") " (adicional)" else "" },
                valor = dinheiro(total),
                destaque = true
            )
            linha.setOnClickListener { if (tecnicoId != null) pagarRepasse(tecnicoId, itens, total) }
            lista.addView(linha)
        }
    }

    private fun pagarRepasse(tecnicoId: Long, itens: List<RepasseResponse>, total: Double) {
        val primeiro = itens.first()
        val detalhe = itens.joinToString("\n") {
            "• #%03d %s: %s de %s".format(it.chamadoId ?: 0, it.chamadoTitulo ?: "",
                dinheiro(it.valorRepasse), dinheiro(it.valorPago))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Repasse para ${primeiro.tecnicoNome}")
            .setMessage("Total: ${dinheiro(total)}\nChave Pix: ${primeiro.chavePix ?: "não informada"}\n\n$detalhe\n\n" +
                    "1) Copie a chave e faça o Pix no app do banco da plataforma.\n2) Volte aqui e toque em JÁ FIZ O PIX.")
            .setNeutralButton("Copiar chave") { _, _ ->
                val chave = primeiro.chavePix ?: return@setNeutralButton
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("Chave Pix", chave))
                Toast.makeText(this, "Chave Pix copiada", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Fechar", null)
            .setPositiveButton("Já fiz o Pix") { _, _ ->
                pedirTexto(
                    titulo = "Confirmar repasse de ${dinheiro(total)}",
                    explicacao = "Opcional: anote a identificação do Pix (ex.: código E2E ou data/hora) para consultar depois.",
                    dica = "Identificação do Pix (opcional)",
                    inicial = null,
                    minimo = 0,
                    botao = "Marcar como pago"
                ) { obs ->
                    acao("Repasse marcado como pago.") {
                        RetrofitClient.api.adminPagarRepasse(tecnicoId, PagarRepasseRequest(obs.ifBlank { null }))
                    }
                }
            }
            .show()
    }

    private fun mostrarPrecos(itens: List<SubcategoriaAdmin>) {
        limpar(if (itens.isEmpty()) "Nenhum problema cadastrado." else null)
        itens.forEach { s ->
            val linha = novaLinha()
            val ativo = s.ativo != false
            preencher(
                linha,
                topo = (s.categoriaNome ?: "").uppercase(),
                titulo = s.nome,
                info = s.descricao ?: "",
                etiqueta = if (ativo) null else "Desativado",
                corEtiqueta = if (ativo) null else "#D47F7F",
                valor = dinheiro(s.valorBase)
            )
            linha.alpha = if (ativo) 1f else 0.55f
            linha.setOnClickListener { editarPreco(s) }
            lista.addView(linha)
        }
    }

    private fun editarPreco(s: SubcategoriaAdmin?) {
        if (categorias.isEmpty()) {
            mostrarMensagem("Carregando categorias… tente de novo em instantes.")
            carregarLista()
            return
        }
        val visual = LayoutInflater.from(this).inflate(R.layout.dialog_admin_preco, null)
        val chips = visual.findViewById<ChipGroup>(R.id.chipsCategoria)
        val tilNome = visual.findViewById<TextInputLayout>(R.id.tilNome)
        val etNome = visual.findViewById<TextInputEditText>(R.id.etNome)
        val etDescricao = visual.findViewById<TextInputEditText>(R.id.etDescricao)
        val tilValor = visual.findViewById<TextInputLayout>(R.id.tilValor)
        val etValor = visual.findViewById<TextInputEditText>(R.id.etValor)
        val swAtivo = visual.findViewById<MaterialSwitch>(R.id.swAtivo)
        val lerValor = etValor.aplicarMascaraDinheiro()

        categorias.forEach { c ->
            val chip = criarChip(this, c.nome)
            chip.id = View.generateViewId()
            chip.tag = c.id
            chip.isChecked = c.id == (s?.categoriaId ?: categorias.first().id)
            chips.addView(chip)
        }
        if (s != null) {
            etNome.setText(s.nome)
            etDescricao.setText(s.descricao ?: "")
            etValor.setText((s.valorBase * 100).roundToLong().toString())
            swAtivo.isChecked = s.ativo != false
        }

        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(if (s == null) "Novo problema" else "Editar preço")
            .setView(visual)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar", null)
            .show()

        dialogo.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            tilNome.error = null
            tilValor.error = null
            val categoriaId = (0 until chips.childCount).map { chips.getChildAt(it) as Chip }
                .firstOrNull { it.isChecked }?.tag as? Long
            val nome = etNome.text.toString().trim()
            val valor = lerValor()
            when {
                categoriaId == null -> mostrarMensagem("Escolha a categoria.")
                nome.length < 3 -> tilNome.error = "Mínimo 3 letras"
                valor < 1.0 -> tilValor.error = "Mínimo R$ 1,00"
                else -> {
                    val corpo = SubcategoriaAdminRequest(categoriaId, nome,
                        etDescricao.text.toString().trim().ifBlank { null }, valor, swAtivo.isChecked)
                    dialogo.dismiss()
                    acao(if (s == null) "Problema criado." else "Preço atualizado.") {
                        if (s == null) RetrofitClient.api.adminCriarSubcategoria(corpo)
                        else RetrofitClient.api.adminAtualizarSubcategoria(s.id, corpo)
                    }
                }
            }
        }
    }

    private fun acao(sucesso: String, chamada: suspend () -> retrofit2.Response<*>) {
        swipe.isRefreshing = true
        lifecycleScope.launch {
            try {
                val resposta = chamada()
                if (resposta.isSuccessful) {
                    mostrarMensagem(sucesso)
                    carregarTudo()
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível concluir (código ${resposta.code()})."))
                    swipe.isRefreshing = false
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
                swipe.isRefreshing = false
            }
        }
    }

    private fun pedirTexto(
        titulo: String, explicacao: String, dica: String, inicial: String?,
        minimo: Int, botao: String, aoConfirmar: (String) -> Unit
    ) {
        val visual = LayoutInflater.from(this).inflate(R.layout.dialog_texto, null)
        visual.findViewById<TextView>(R.id.tvExplicacao).text = explicacao
        val til = visual.findViewById<TextInputLayout>(R.id.tilTexto)
        val et = visual.findViewById<TextInputEditText>(R.id.etTexto)
        et.hint = dica
        et.setText(inicial ?: "")
        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(titulo)
            .setView(visual)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(botao, null)
            .show()
        dialogo.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val texto = et.text.toString().trim()
            if (texto.length < minimo) {
                til.error = "Escreva pelo menos $minimo caracteres"
            } else {
                dialogo.dismiss()
                aoConfirmar(texto)
            }
        }
    }

    private fun sair() {
        File(cacheDir, "documentos").deleteRecursively()
        Sessao.sair()
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
