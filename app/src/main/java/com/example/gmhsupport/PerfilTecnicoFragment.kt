package com.example.gmhsupport

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class PerfilTecnicoFragment : Fragment(R.layout.fragment_perfil_tecnico) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<TextView>(R.id.tvNome).text = Sessao.nome
        view.findViewById<TextView>(R.id.tvEmail).text = Sessao.email
        view.findViewById<TextView>(R.id.tvIniciais).text = iniciais(Sessao.nome)

        view.findViewById<MaterialButton>(R.id.btnSair).setOnClickListener {
            Sessao.sair()
            TecnicoActivity.meuId = null
            val intent = Intent(requireContext(), LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        val view = view ?: return

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val perfil = RetrofitClient.api.tecnicoMe()
                perfil.body()?.let { t ->
                    TecnicoActivity.meuId = t.id
                    view.findViewById<TextView>(R.id.tvNome).text = t.nome
                    view.findViewById<TextView>(R.id.tvEmail).text = t.email
                    view.findViewById<TextView>(R.id.tvIniciais).text = iniciais(t.nome)
                    view.findViewById<TextView>(R.id.tvEspecialidade).text =
                        if (t.especialidade.isNullOrBlank()) "Técnico" else "Técnico · ${t.especialidade}"
                }

                val numeros = RetrofitClient.api.estatisticas()
                numeros.body()?.let { e ->
                    view.findViewById<TextView>(R.id.tvFinalizados).text = (e.totalFinalizados ?: 0L).toString()
                    view.findViewById<TextView>(R.id.tvNota).text =
                        if ((e.notaMedia ?: 0.0) > 0) "%.1f ★".format(e.notaMedia).replace('.', ',') else "—"
                    view.findViewById<TextView>(R.id.tvTempo).text =
                        if ((e.tempoMedioEmMinutos ?: 0L) > 0L) duracaoTexto(e.tempoMedioEmMinutos ?: 0L) else "—"
                    view.findViewById<TextView>(R.id.tvRecebido).text = dinheiro(e.valorRecebido)
                    view.findViewById<TextView>(R.id.tvAReceber).text =
                        if ((e.valorAReceber ?: 0.0) > 0.0) "A RECEBER: ${dinheiro(e.valorAReceber)}" else ""
                }
            } catch (e: Exception) {
            }
        }
    }
}
