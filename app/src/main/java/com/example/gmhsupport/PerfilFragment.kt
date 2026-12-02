package com.example.gmhsupport

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var tvIniciais: TextView
    private lateinit var tvNome: TextView
    private lateinit var tvEmail: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvIniciais = view.findViewById(R.id.tvIniciais)
        tvNome = view.findViewById(R.id.tvNome)
        tvEmail = view.findViewById(R.id.tvEmail)

        view.findViewById<View>(R.id.itemEditarPerfil).setOnClickListener {
            startActivity(Intent(requireContext(), EditarPerfilActivity::class.java))
        }
        view.findViewById<View>(R.id.itemAlterarSenha).setOnClickListener {
            startActivity(Intent(requireContext(), AlterarSenhaActivity::class.java))
        }
        view.findViewById<View>(R.id.itemAjuda).setOnClickListener {
            startActivity(Intent(requireContext(), AjudaActivity::class.java))
        }

        view.findViewById<MaterialButton>(R.id.btnSair).setOnClickListener {
            Sessao.sair()
            val intent = Intent(requireContext(), LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()

        mostrarDados(Sessao.nome, Sessao.email)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.meuPerfil()
                val dados = resposta.body()
                if (resposta.isSuccessful && dados != null) {
                    mostrarDados(dados.nome, dados.email)
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun mostrarDados(nome: String, email: String) {
        tvNome.text = nome
        tvEmail.text = email
        tvIniciais.text = iniciais(nome)
    }
}
