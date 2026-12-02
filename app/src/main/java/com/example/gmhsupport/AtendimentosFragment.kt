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
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.launch
import java.io.IOException

class AtendimentosFragment : Fragment(R.layout.fragment_atendimentos) {

    private var chamados: List<ChamadoResponse> = emptyList()
    private var mostrandoResolvidos = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val chips = view.findViewById<ChipGroup>(R.id.chipsFiltro)
        val chipAndamento = criarChip(requireContext(), "Em andamento")
        val chipResolvidos = criarChip(requireContext(), "Resolvidos")
        chipAndamento.id = View.generateViewId()
        chipResolvidos.id = View.generateViewId()
        chips.addView(chipAndamento)
        chips.addView(chipResolvidos)
        chipAndamento.isChecked = true
        chips.setOnCheckedStateChangeListener { _, ids ->
            mostrandoResolvidos = ids.firstOrNull() == chipResolvidos.id
            mostrarLista(view)
        }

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
                val resposta = RetrofitClient.api.meusAtendimentos()
                val corpo = resposta.body()
                if (resposta.isSuccessful && corpo != null) {
                    chamados = corpo.lista()
                    mostrarLista(view)
                } else {
                    tvVazio.text = mensagemErro(resposta, "Não foi possível carregar (código ${resposta.code()}).")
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

    private fun mostrarLista(view: View) {
        val lista = view.findViewById<LinearLayout>(R.id.listaChamados)
        val tvVazio = view.findViewById<TextView>(R.id.tvVazio)

        val filtrados = if (mostrandoResolvidos) {
            chamados.filter { it.statusId == 4L }
                .sortedByDescending { lerData(it.dataFechamento)?.time ?: 0L }
        } else {
            chamados.filter { it.statusId == 2L || it.statusId == 3L || it.statusId == 6L }
                .sortedWith(compareBy<ChamadoResponse>({ pesoPrioridade(it.prioridade) }, { lerData(it.dataAbertura)?.time ?: 0L }))
        }

        lista.removeAllViews()
        filtrados.forEach { c ->
            val card = criarCardChamadoTecnico(layoutInflater, lista, c)
            card.setOnClickListener {
                val intent = Intent(requireContext(), AtendimentoActivity::class.java)
                intent.putExtra(AtendimentoActivity.EXTRA_ID, c.id)
                startActivity(intent)
            }
            lista.addView(card)
        }

        if (filtrados.isEmpty()) {
            tvVazio.text = if (mostrandoResolvidos) "Você ainda não finalizou nenhum chamado."
            else "Nenhum atendimento em andamento. Assuma um chamado na Fila."
            tvVazio.visibility = View.VISIBLE
        } else {
            tvVazio.visibility = View.GONE
        }
    }
}
