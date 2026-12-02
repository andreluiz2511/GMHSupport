package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.launch
import java.io.IOException

class FilaFragment : Fragment(R.layout.fragment_fila) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.tvSaudacao).text = saudacao()
        view.findViewById<TextView>(R.id.tvNome).text = Sessao.nome.split(" ").first()
        view.findViewById<TextView>(R.id.tvIniciais).text = iniciais(Sessao.nome)

        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)
        swipe.setColorSchemeColors(Color.parseColor("#5980A6"))
        swipe.setProgressBackgroundColorSchemeColor(Color.parseColor("#161A1D"))
        swipe.setOnRefreshListener { carregar(view) }
    }

    override fun onResume() {
        super.onResume()
        view?.let { carregar(it) }
    }

    private fun carregar(view: View) {
        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)
        val progresso = view.findViewById<View>(R.id.progresso)
        val tvVazio = view.findViewById<TextView>(R.id.tvVazio)
        val lista = view.findViewById<LinearLayout>(R.id.listaChamados)

        if (lista.childCount == 0 && !swipe.isRefreshing) progresso.visibility = View.VISIBLE
        tvVazio.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.fila()
                val corpo = resposta.body()
                if (resposta.isSuccessful && corpo != null) {
                    val chamados = corpo.lista<ChamadoResponse>()
                        .filter { it.statusId == 1L }
                        .sortedWith(compareBy<ChamadoResponse>({ pesoPrioridade(it.prioridade) }, { lerData(it.dataAbertura)?.time ?: 0L }))

                    view.findViewById<TextView>(R.id.tvQtdFila).text = chamados.size.toString()
                    view.findViewById<TextView>(R.id.tvQtdCriticos).text =
                        chamados.count { it.prioridade == "urgente" }.toString()

                    lista.removeAllViews()
                    chamados.forEach { c ->
                        val card = criarCardChamadoTecnico(layoutInflater, lista, c)
                        card.setOnClickListener { abrirChamado(c.id) }
                        lista.addView(card)
                    }
                    if (chamados.isEmpty()) {
                        tvVazio.text = "Nenhum chamado na fila. Bom trabalho!"
                        tvVazio.visibility = View.VISIBLE
                    }
                } else {
                    tvVazio.text = mensagemErro(resposta, "Não foi possível carregar a fila (código ${resposta.code()}).")
                    tvVazio.visibility = View.VISIBLE
                }
            } catch (e: IOException) {
                tvVazio.text = "Sem conexão com o servidor."
                tvVazio.visibility = View.VISIBLE
            } finally {
                progresso.visibility = View.GONE
                swipe.isRefreshing = false
            }
        }
    }

    private fun abrirChamado(id: Long) {
        val intent = Intent(requireContext(), AtendimentoActivity::class.java)
        intent.putExtra(AtendimentoActivity.EXTRA_ID, id)
        startActivity(intent)
    }
}
