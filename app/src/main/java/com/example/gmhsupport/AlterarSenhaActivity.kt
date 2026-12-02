package com.example.gmhsupport

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.TextViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import java.io.IOException

class AlterarSenhaActivity : AppCompatActivity() {

    private lateinit var tilAtual: TextInputLayout
    private lateinit var etAtual: TextInputEditText
    private lateinit var etNova: TextInputEditText
    private lateinit var etConfirmar: TextInputEditText
    private lateinit var tvRegraTamanho: TextView
    private lateinit var tvRegraIgual: TextView
    private lateinit var tvRegraDiferente: TextView
    private lateinit var btnSalvar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_alterar_senha)

        tilAtual = findViewById(R.id.tilAtual)
        etAtual = findViewById(R.id.etAtual)
        etNova = findViewById(R.id.etNova)
        etConfirmar = findViewById(R.id.etConfirmar)
        tvRegraTamanho = findViewById(R.id.tvRegraTamanho)
        tvRegraIgual = findViewById(R.id.tvRegraIgual)
        tvRegraDiferente = findViewById(R.id.tvRegraDiferente)
        btnSalvar = findViewById(R.id.btnSalvar)

        etAtual.doAfterTextChanged { tilAtual.error = null; validar() }
        etNova.doAfterTextChanged { validar() }
        etConfirmar.doAfterTextChanged { validar() }
        validar()

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        btnSalvar.setOnClickListener { salvar() }
    }

    private fun validar() {
        val atual = etAtual.text.toString()
        val nova = etNova.text.toString()
        val confirmar = etConfirmar.text.toString()

        val tamanhoOk = nova.length >= 6
        val igualOk = nova.isNotEmpty() && nova == confirmar
        val diferenteOk = nova.isNotEmpty() && nova != atual

        marcar(tvRegraTamanho, tamanhoOk)
        marcar(tvRegraIgual, igualOk)
        marcar(tvRegraDiferente, diferenteOk)

        btnSalvar.isEnabled = atual.isNotEmpty() && tamanhoOk && igualOk && diferenteOk
    }

    private fun marcar(regra: TextView, ok: Boolean) {
        val cor = if (ok) Color.parseColor("#74B58E") else Color.parseColor("#80FFFFFF")
        regra.setTextColor(cor)
        TextViewCompat.setCompoundDrawableTintList(regra, ColorStateList.valueOf(cor))
    }

    private fun salvar() {
        btnSalvar.isEnabled = false
        btnSalvar.text = "ALTERANDO..."

        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.alterarSenha(
                    AlterarSenhaRequest(etAtual.text.toString(), etNova.text.toString())
                )
                when {
                    resposta.isSuccessful -> {
                        Toast.makeText(this@AlterarSenhaActivity, "Senha alterada!", Toast.LENGTH_SHORT).show()
                        finish()
                        return@launch
                    }
                    resposta.code() == 409 || resposta.code() == 400 ->
                        tilAtual.error = mensagemErro(resposta, "Senha atual incorreta")
                    else -> mostrarMensagem(mensagemErro(resposta, "Não foi possível alterar a senha."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor.")
            }
            btnSalvar.text = "ALTERAR SENHA"
            validar()
        }
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
