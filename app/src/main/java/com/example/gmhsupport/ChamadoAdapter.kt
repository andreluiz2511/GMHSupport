package com.example.gmhsupport

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.RecyclerView

class ChamadoAdapter(
    private val aoClicar: (ChamadoResponse) -> Unit
) : RecyclerView.Adapter<ChamadoAdapter.ChamadoViewHolder>() {

    private var chamados: List<ChamadoResponse> = emptyList()

    fun atualizar(novos: List<ChamadoResponse>) {
        chamados = novos
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = chamados.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChamadoViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_chamado, parent, false)
        return ChamadoViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChamadoViewHolder, position: Int) {
        val chamado = chamados[position]
        holder.bind(chamado)
        holder.itemView.setOnClickListener { aoClicar(chamado) }
    }

    class ChamadoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvId: TextView = itemView.findViewById(R.id.tvId)
        private val tvTitulo: TextView = itemView.findViewById(R.id.tvTitulo)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        private val tvInfo: TextView = itemView.findViewById(R.id.tvInfo)
        private val faixaCritico: View = itemView.findViewById(R.id.faixaCritico)

        fun bind(chamado: ChamadoResponse) {
            tvId.text = "#%02d".format(chamado.id)
            tvTitulo.text = chamado.titulo

            val naoPago = chamado.statusId == 1L &&
                (chamado.statusPagamento == "aguardando_pix" || chamado.statusPagamento == "pendente")
            val cor = if (naoPago) corStatusPagamento(chamado.statusPagamento) else corStatus(chamado.statusId)
            tvStatus.text = if (naoPago) nomeStatusPagamento(chamado.statusPagamento) else nomeStatus(chamado.statusId)
            tvStatus.setTextColor(cor)
            tvStatus.background = fundoEtiqueta(itemView.context, cor)

            val prioridade = "<font color='${corPrioridadeHex(chamado.prioridade)}'>${nomePrioridade(chamado.prioridade)}</font>"
            val categoria = chamado.categoriaNome ?: "Sem categoria"
            val tempo = tempoRelativo(chamado.dataAbertura)
            tvInfo.text = HtmlCompat.fromHtml("$prioridade  |  $categoria  |  $tempo", HtmlCompat.FROM_HTML_MODE_LEGACY)

            faixaCritico.visibility = if (chamado.prioridade == "urgente") View.VISIBLE else View.INVISIBLE
        }
    }
}
