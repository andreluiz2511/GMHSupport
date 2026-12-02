package com.example.gmhsupport

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import java.io.IOException

class EditarPerfilActivity : AppCompatActivity() {

    private lateinit var tilNome: TextInputLayout
    private lateinit var tilCelular: TextInputLayout
    private lateinit var etNome: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etCelular: TextInputEditText
    private lateinit var etEndereco: TextInputEditText
    private lateinit var tvIniciais: TextView
    private lateinit var btnSalvar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_editar_perfil)

        tilNome = findViewById(R.id.tilNome)
        tilCelular = findViewById(R.id.tilCelular)
        etNome = findViewById(R.id.etNome)
        etEmail = findViewById(R.id.etEmail)
        etCelular = findViewById(R.id.etCelular)
        etEndereco = findViewById(R.id.etEndereco)
        tvIniciais = findViewById(R.id.tvIniciais)
        btnSalvar = findViewById(R.id.btnSalvar)

        etCelular.aplicarMascaraTelefone()

        etNome.setText(Sessao.nome)
        etEmail.setText(Sessao.email)
        tvIniciais.text = iniciais(Sessao.nome)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnCancelar).setOnClickListener { finish() }
        btnSalvar.setOnClickListener { salvar() }

        carregar()
    }

    private fun carregar() {
        val progresso = findViewById<ProgressBar>(R.id.progresso)
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.meuPerfil()
                val dados = resposta.body()
                if (resposta.isSuccessful && dados != null) {
                    etNome.setText(dados.nome)
                    etEmail.setText(dados.email)
                    etCelular.setText(dados.telefone ?: "")
                    etEndereco.setText(dados.endereco ?: "")
                    tvIniciais.text = iniciais(dados.nome)
                    btnSalvar.isEnabled = true
                } else {
                    mostrarMensagem(mensagemErro(resposta, "Não foi possível carregar seus dados."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            } finally {
                progresso.visibility = View.GONE
            }
        }
    }

    private fun salvar() {
        val nome = etNome.text.toString().trim()
        val celular = etCelular.text.toString().trim()
        val endereco = etEndereco.text.toString().trim()

        tilNome.error = null
        tilCelular.error = null
        if (nome.length < 3) { tilNome.error = "Informe seu nome (mínimo 3 letras)"; return }
        if (celular.isNotEmpty() && celular.count { it.isDigit() } < 10) { tilCelular.error = "Celular incompleto"; return }

        btnSalvar.isEnabled = false
        btnSalvar.text = "SALVANDO..."

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.atualizarPerfil(
                    UsuarioUpdateRequest(nome, celular.ifEmpty { null }, endereco.ifEmpty { null })
                )
                if (resposta.isSuccessful) {
                    Sessao.atualizarNome(resposta.body()?.nome ?: nome)
                    Toast.makeText(this@EditarPerfilActivity, "Perfil atualizado!", Toast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }
                mostrarMensagem(mensagemErro(resposta, "Não foi possível salvar."))
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
            btnSalvar.isEnabled = true
            btnSalvar.text = "SALVAR"
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
