package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import java.io.IOException

class InicioFragment : Fragment(R.layout.fragment_inicio) {

    private val adapter = ChamadoAdapter { chamado ->
        val intent = Intent(requireContext(), DetalheChamadoActivity::class.java)
        intent.putExtra(DetalheChamadoActivity.EXTRA_ID, chamado.id)
        startActivity(intent)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val lista = view.findViewById<RecyclerView>(R.id.listaChamados)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adapter

        view.findViewById<TextView>(R.id.tvSaudacao).text = saudacao()
        view.findViewById<TextView>(R.id.tvNome).text = Sessao.nome.split(" ").first()
        view.findViewById<TextView>(R.id.tvIniciais).text = iniciais(Sessao.nome)

        view.findViewById<MaterialButton>(R.id.btnNovoChamado).setOnClickListener {
            (requireActivity() as ClienteActivity).irParaNovoChamado()
        }

        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)
        swipe.setColorSchemeColors(Color.parseColor("#5980A6"))
        swipe.setProgressBackgroundColorSchemeColor(Color.parseColor("#161A1D"))
        swipe.setOnRefreshListener { carregarChamados(view) }
    }

    override fun onResume() {
        super.onResume()
        view?.let {
            it.findViewById<TextView>(R.id.tvNome).text = Sessao.nome.split(" ").first()
            it.findViewById<TextView>(R.id.tvIniciais).text = iniciais(Sessao.nome)
            carregarChamados(it)
        }
    }

    private fun carregarChamados(view: View) {
        val progresso = view.findViewById<ProgressBar>(R.id.progresso)
        val tvVazio = view.findViewById<TextView>(R.id.tvVazio)

        val swipe = view.findViewById<SwipeRefreshLayout>(R.id.swipe)

        if (adapter.itemCount == 0 && !swipe.isRefreshing) progresso.visibility = View.VISIBLE
        tvVazio.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.meusChamados()
                val corpo = resposta.body()

                if (resposta.isSuccessful && corpo != null) {
                    val chamados = corpo.lista<ChamadoResponse>()
                    mostrarContadores(view, chamados)
                    adapter.atualizar(chamados)
                    if (chamados.isEmpty()) {
                        tvVazio.text = "Você ainda não abriu nenhum chamado."
                        tvVazio.visibility = View.VISIBLE
                    }
                } else {
                    tvVazio.text = "Não foi possível carregar os chamados (código ${resposta.code()})."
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

    private fun mostrarContadores(view: View, chamados: List<ChamadoResponse>) {
        view.findViewById<TextView>(R.id.tvQtdAbertos).text = chamados.count { it.statusId == 1L }.toString()
        view.findViewById<TextView>(R.id.tvQtdAtendimento).text = chamados.count { it.statusId == 2L }.toString()
        view.findViewById<TextView>(R.id.tvQtdAguardando).text = chamados.count { it.statusId == 3L || it.statusId == 6L }.toString()
        view.findViewById<TextView>(R.id.tvQtdResolvidos).text = chamados.count { it.statusId == 4L }.toString()
    }
}
