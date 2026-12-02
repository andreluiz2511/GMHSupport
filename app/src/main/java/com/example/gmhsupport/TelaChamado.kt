package com.example.gmhsupport

import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.progressindicator.LinearProgressIndicator

fun AppCompatActivity.mostrarCabecalhoChamado(c: ChamadoResponse) {
    findViewById<TextView>(R.id.tvTitulo).text = c.titulo
    findViewById<TextView>(R.id.tvDescricao).text =
        listOfNotNull(c.subcategoriaNome?.let { "Problema: $it" }, c.descricao).joinToString("\n\n")

    val tvStatus = findViewById<TextView>(R.id.tvStatus)
    val corSt = corStatus(c.statusId)
    tvStatus.text = nomeStatus(c.statusId)
    tvStatus.setTextColor(corSt)
    tvStatus.background = fundoEtiqueta(this, corSt)

    val tvCategoria = findViewById<TextView>(R.id.tvCategoria)
    tvCategoria.text = c.categoriaNome ?: "Sem categoria"
    tvCategoria.setTextColor(Color.parseColor("#80FFFFFF"))
    tvCategoria.background = fundoEtiqueta(this, Color.parseColor("#33FFFFFF"))

    val tvPrioridade = findViewById<TextView>(R.id.tvPrioridade)
    val corPr = Color.parseColor(corPrioridadeHex(c.prioridade))
    tvPrioridade.text = "Prioridade ${nomePrioridade(c.prioridade).lowercase()}"
    tvPrioridade.setTextColor(corPr)
    tvPrioridade.background = fundoEtiqueta(this, corPr)

    mostrarPrazo(c)
}

fun AppCompatActivity.mostrarPrazo(c: ChamadoResponse) {
    val card = findViewById<View>(R.id.cardPrazo)
    val abertura = lerData(c.dataAbertura)
    val prazo = vencimento(c.dataAbertura, c.prioridade)
    val aberto = c.statusId == 1L || c.statusId == 2L || c.statusId == 3L

    if (!aberto || abertura == null || prazo == null) {
        card.visibility = View.GONE
        return
    }
    card.visibility = View.VISIBLE

    val agora = System.currentTimeMillis()
    val total = (prazo.time - abertura.time).coerceAtLeast(1L)
    val porcentagem = (((agora - abertura.time) * 100) / total).toInt().coerceIn(0, 100)
    val restanteMin = (prazo.time - agora) / 60_000

    val tvRestante = findViewById<TextView>(R.id.tvPrazoRestante)
    val barra = findViewById<LinearProgressIndicator>(R.id.barraPrazo)
    val cor = if (restanteMin >= 0) Color.parseColor("#DDA15E") else Color.parseColor("#D47F7F")

    tvRestante.text = if (restanteMin >= 0) "${duracaoTexto(restanteMin)} restantes"
    else "Atrasado ${duracaoTexto(-restanteMin)}"
    tvRestante.setTextColor(cor)
    barra.setIndicatorColor(cor)
    barra.setProgressCompat(porcentagem, false)

    findViewById<TextView>(R.id.tvAbertoEm).text = "Aberto ${dataCurta(abertura).lowercase()}"
    findViewById<TextView>(R.id.tvVence).text = "Vence ${dataCurta(prazo).lowercase()}"
}

fun AppCompatActivity.mostrarHistorico(c: ChamadoResponse, historico: List<HistoricoResponse>, souTecnico: Boolean) {
    val lista = findViewById<LinearLayout>(R.id.listaHistorico)
    lista.removeAllViews()

    val registros = historico
        .sortedByDescending { lerData(it.dataRegistro)?.time ?: 0L }
        .map { h ->
            val autor = when {
                h.tecnicoNome != null -> if (souTecnico) "Você" else h.tecnicoNome
                h.usuarioNome != null -> if (souTecnico) h.usuarioNome else "Você"
                else -> "Sistema"
            }
            Pair(h.descricao, "$autor · ${dataCurta(lerData(h.dataRegistro))}")
        }
        .toMutableList()
    val abertoPor = if (souTecnico) "Chamado aberto por ${c.usuarioNome ?: "cliente"}" else "Chamado aberto por você"
    registros.add(Pair(abertoPor, dataCurta(lerData(c.dataAbertura))))

    registros.forEachIndexed { indice, (texto, info) ->
        val item = layoutInflater.inflate(R.layout.item_historico, lista, false)
        item.findViewById<TextView>(R.id.tvTextoHistorico).text = texto
        item.findViewById<TextView>(R.id.tvInfoHistorico).text = info
        if (indice == 0) item.findViewById<View>(R.id.marcador).setBackgroundResource(R.drawable.bg_marcador_ativo)
        if (indice == registros.lastIndex) item.findViewById<View>(R.id.linha).visibility = View.INVISIBLE
        lista.addView(item)
    }
}

fun AppCompatActivity.mostrarPagamento(p: PagamentoResponse?) {
    val card = findViewById<View>(R.id.cardPagamento)
    if (p == null) {
        card.visibility = View.GONE
        return
    }
    card.visibility = View.VISIBLE

    findViewById<TextView>(R.id.tvValorPagamento).text = dinheiro(p.valor)

    val tvStatus = findViewById<TextView>(R.id.tvStatusPagamento)
    val cor = corStatusPagamento(p.status)
    tvStatus.text = nomeStatusPagamento(p.status)
    tvStatus.setTextColor(cor)
    tvStatus.background = fundoEtiqueta(this, cor)

    val finalCartao = p.cartaoFinal?.let { " final $it" } ?: ""
    val detalhe = when (p.forma) {
        "credito" -> "Crédito${finalCartao} · ${p.parcelas ?: 1}x"
        "debito" -> "Débito$finalCartao"
        "pix" -> "Pix"
        else -> if (p.meio == "checkout") "Cartão (Mercado Pago)" else "Mercado Pago"
    }
    val situacao = when (p.status) {
        "pago" -> "$detalhe · pago ${dataCurta(lerData(p.dataPagamento)).lowercase()}"
        "aguardando_pix" -> p.mensagem ?: "Pix gerado, aguardando o pagamento"
        "pendente" -> p.mensagem?.takeIf { !it.startsWith("Aguardando") } ?: "Falta pagar com cartão no Mercado Pago"
        "estornado" -> "$detalhe · valor devolvido (chamado cancelado)"
        else -> detalhe
    }
    val composicao = if (p.valorServico != null && (p.valorDeslocamento ?: 0.0) > 0.0)
        "\nServiço ${dinheiro(p.valorServico)} + deslocamento ${dinheiro(p.valorDeslocamento)}" else ""
    findViewById<TextView>(R.id.tvInfoPagamento).text = situacao + composicao
}

fun AppCompatActivity.mostrarLocal(c: ChamadoResponse, mostrarRota: Boolean, aoAbrirRota: () -> Unit) {
    val card = findViewById<View>(R.id.cardLocal)
    if (c.enderecoAtendimento.isNullOrBlank()) {
        card.visibility = View.GONE
        return
    }
    card.visibility = View.VISIBLE
    findViewById<TextView>(R.id.tvEnderecoLocal).text = c.enderecoAtendimento
    findViewById<TextView>(R.id.tvInfoLocal).text = listOfNotNull(
        c.complemento?.takeIf { it.isNotBlank() },
        c.distanciaKm?.let { "${kmTexto(it)} do SENAC Jurubatuba" }
    ).joinToString(" · ")

    val btn = findViewById<View>(R.id.btnRotaMaps)
    val temCoordenadas = c.latitude != null && c.longitude != null
    btn.visibility = if (mostrarRota && temCoordenadas) View.VISIBLE else View.GONE
    btn.setOnClickListener { aoAbrirRota() }
}

fun AppCompatActivity.mostrarAdicional(c: ChamadoResponse, souTecnico: Boolean) {
    val card = findViewById<View>(R.id.cardAdicional)
    val valor = c.valorAdicional
    if (valor == null) {
        card.visibility = View.GONE
        return
    }
    card.visibility = View.VISIBLE
    findViewById<TextView>(R.id.tvValorAdicional).text = dinheiro(valor)
    findViewById<TextView>(R.id.tvMotivoAdicional).text = c.motivoAdicional ?: ""

    val (rotulo, corHex) = when {
        c.statusAdicional == "pendente" -> "Aguardando resposta" to "#E0C36A"
        c.statusAdicional == "aceito" && c.statusPagamentoAdicional == "pago" -> "Pago" to "#74B58E"
        c.statusAdicional == "aceito" && c.statusPagamentoAdicional == "estornado" -> "Estornado" to "#9AA3AD"
        c.statusAdicional == "aceito" -> "Aguardando pagamento" to "#DDA15E"
        else -> "Recusado" to "#D47F7F"
    }
    val tvStatus = findViewById<TextView>(R.id.tvStatusAdicional)
    val cor = android.graphics.Color.parseColor(corHex)
    tvStatus.text = rotulo
    tvStatus.setTextColor(cor)
    tvStatus.background = fundoEtiqueta(this, cor)

    findViewById<TextView>(R.id.tvInfoAdicional).text = when {
        c.statusAdicional == "pendente" && souTecnico -> "Aguardando o cliente aceitar ou recusar."
        c.statusAdicional == "pendente" -> "O técnico pediu este valor porque o serviço é maior ou diferente do solicitado."
        c.statusAdicional == "recusado" && c.decisaoAdicional == null && souTecnico ->
            "O cliente recusou. Você pode continuar pelo valor original ou cancelar o chamado (o cliente recebe o estorno)."
        c.statusAdicional == "recusado" && c.decisaoAdicional == null -> "Você recusou. O técnico vai decidir se continua pelo valor original."
        c.statusAdicional == "recusado" && c.decisaoAdicional == "continuar" -> "Recusado: o atendimento seguiu pelo valor original."
        c.statusAdicional == "recusado" -> "Recusado: o técnico cancelou o atendimento e o valor foi estornado."
        c.statusPagamentoAdicional == "aguardando_pix" -> "Aceito: aguardando o pagamento do Pix."
        c.statusPagamentoAdicional == "pendente" -> "Aceito: aguardando o pagamento com cartão."
        else -> "Aceito e pago."
    }
}

fun AppCompatActivity.mostrarAvaliacao(avaliacao: AvaliacaoResponse?, titulo: String) {
    val card = findViewById<View>(R.id.cardAvaliacao)
    if (avaliacao == null) {
        card.visibility = View.GONE
        return
    }
    card.visibility = View.VISIBLE
    findViewById<TextView>(R.id.tvTituloAvaliacao).text = titulo
    val nota = avaliacao.nota.coerceIn(0, 5)
    findViewById<TextView>(R.id.tvEstrelas).text = "★".repeat(nota) + "☆".repeat(5 - nota)
    val comentario = findViewById<TextView>(R.id.tvComentarioAvaliacao)
    comentario.text = avaliacao.comentario ?: ""
    comentario.visibility = if (avaliacao.comentario.isNullOrBlank()) View.GONE else View.VISIBLE
}
