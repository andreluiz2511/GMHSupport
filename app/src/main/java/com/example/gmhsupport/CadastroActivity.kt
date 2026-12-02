package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

class CadastroActivity : AppCompatActivity() {

    private lateinit var tilNome: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilCelular: TextInputLayout
    private lateinit var tilSenha: TextInputLayout
    private lateinit var etNome: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etCelular: TextInputEditText
    private lateinit var etSenha: TextInputEditText
    private lateinit var etEndereco: TextInputEditText
    private lateinit var cbTermos: MaterialCheckBox
    private lateinit var btnCriarConta: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_cadastro)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, maxOf(barras.bottom, teclado.bottom))
            insets
        }

        tilNome = findViewById(R.id.tilNome)
        tilEmail = findViewById(R.id.tilEmail)
        tilCelular = findViewById(R.id.tilCelular)
        tilSenha = findViewById(R.id.tilSenha)
        etNome = findViewById(R.id.etNome)
        etEmail = findViewById(R.id.etEmail)
        etCelular = findViewById(R.id.etCelular)
        etSenha = findViewById(R.id.etSenha)
        etEndereco = findViewById(R.id.etEndereco)

        etCelular.aplicarMascaraTelefone()
        cbTermos = findViewById(R.id.cbTermos)
        btnCriarConta = findViewById(R.id.btnCriarConta)

        cbTermos.text = HtmlCompat.fromHtml(
            "Aceito os <font color='#5980A6'>termos de uso</font> e a " +
                    "<font color='#5980A6'>política de privacidade</font>.",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        val tvEntrar = findViewById<TextView>(R.id.tvEntrar)
        tvEntrar.text = HtmlCompat.fromHtml(
            "Já tem conta? <b><font color='#5980A6'>ENTRAR</font></b>",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )

        tvEntrar.setOnClickListener { finish() }

        btnCriarConta.setOnClickListener { criarConta() }
    }

    private fun criarConta() {
        val nome = etNome.text.toString().trim()
        val email = etEmail.text.toString().trim().lowercase()
        val celular = etCelular.text.toString().trim()
        val senha = etSenha.text.toString()
        val endereco = etEndereco.text.toString().trim()

        tilNome.error = null
        tilEmail.error = null
        tilCelular.error = null
        tilSenha.error = null

        if (nome.length < 3) { tilNome.error = "Informe seu nome (mínimo 3 letras)"; return }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { tilEmail.error = "E-mail inválido"; return }
        if (celular.isNotEmpty() && celular.count { it.isDigit() } < 10) { tilCelular.error = "Celular incompleto"; return }
        if (senha.length < 6) { tilSenha.error = "A senha deve ter no mínimo 6 caracteres"; return }
        if (!cbTermos.isChecked) { mostrarMensagem("Aceite os termos de uso para continuar."); return }

        mostrarCarregando(true)

        lifecycleScope.launch {
            val aviso = launch {
                delay(5000)
                mostrarMensagem("O servidor está iniciando, pode levar até 1 minuto…")
            }
            try {
                val resposta = RetrofitClient.api.cadastrarUsuario(
                    UsuarioRequest(
                        nome = nome,
                        email = email,
                        senha = senha,
                        telefone = celular.ifEmpty { null },
                        endereco = endereco.ifEmpty { null }
                    )
                )

                when {
                    resposta.isSuccessful -> entrarAutomaticamente(email, senha)
                    resposta.code() == 400 -> mostrarMensagem("Verifique os dados informados.")
                    else -> mostrarMensagem("Não foi possível criar a conta. Este e-mail pode já estar cadastrado.")
                }
            } catch (e: IOException) {
                mostrarMensagem("Não foi possível conectar ao servidor. Verifique sua internet.")
            } catch (e: Exception) {
                mostrarMensagem("Erro inesperado: ${e.message}")
            } finally {
                aviso.cancel()
                mostrarCarregando(false)
            }
        }
    }

    private suspend fun entrarAutomaticamente(email: String, senha: String) {
        val resposta = RetrofitClient.api.login(LoginRequest(email, senha))
        val dados = resposta.body()

        if (resposta.isSuccessful && dados != null) {
            Sessao.salvar(dados.token, dados.nome ?: "", email, dados.role)
            val intent = Intent(this, ClienteActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        } else {
            mostrarMensagem("Conta criada! Faça login para continuar.")
            finish()
        }
    }

    private fun mostrarCarregando(carregando: Boolean) {
        btnCriarConta.isEnabled = !carregando
        btnCriarConta.text = if (carregando) "CRIANDO..." else "CRIAR CONTA"
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
