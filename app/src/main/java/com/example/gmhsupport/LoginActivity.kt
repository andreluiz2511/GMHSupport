package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import android.widget.TextView
import androidx.core.text.HtmlCompat

class LoginActivity : AppCompatActivity() {

    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilSenha: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var etSenha: TextInputEditText
    private lateinit var btnEntrar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Sessao.estaLogado) {
            abrirArea()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_login)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(barras.left, barras.top, barras.right, maxOf(barras.bottom, teclado.bottom))
            insets
        }

        tilEmail = findViewById(R.id.tilEmail)
        tilSenha = findViewById(R.id.tilSenha)
        etEmail = findViewById(R.id.etEmail)
        etSenha = findViewById(R.id.etSenha)
        btnEntrar = findViewById(R.id.btnEntrar)

        btnEntrar.setOnClickListener { fazerLogin() }

        findViewById<MaterialButton>(R.id.btnEsqueciSenha).setOnClickListener {
            Toast.makeText(this, "Disponível em breve", Toast.LENGTH_SHORT).show()
        }
        val tvCriarConta = findViewById<TextView>(R.id.tvCriarConta)
        tvCriarConta.text = HtmlCompat.fromHtml(
            "Não tem conta? <b><font color='#5980A6'>CRIAR CONTA</font></b>",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        tvCriarConta.setOnClickListener {
            startActivity(Intent(this, CadastroActivity::class.java))
        }

        val tvSerTecnico = findViewById<TextView>(R.id.tvSerTecnico)
        tvSerTecnico.text = HtmlCompat.fromHtml(
            "É técnico? <b><font color='#5980A6'>QUERO SER TÉCNICO</font></b>",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        tvSerTecnico.setOnClickListener {
            startActivity(Intent(this, CadastroTecnicoActivity::class.java))
        }

        findViewById<TextView>(R.id.tvEntrarAdmin).setOnClickListener {
            startActivity(Intent(this, AdminLoginActivity::class.java))
        }
    }

    private fun fazerLogin() {
        val email = etEmail.text.toString().trim().lowercase()
        val senha = etSenha.text.toString()

        tilEmail.error = null
        tilSenha.error = null
        if (email.isEmpty()) { tilEmail.error = "Informe seu e-mail"; return }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { tilEmail.error = "E-mail inválido"; return }
        if (senha.isEmpty()) { tilSenha.error = "Informe sua senha"; return }

        mostrarCarregando(true)

        lifecycleScope.launch {
            val aviso = launch {
                delay(5000)
                mostrarMensagem("O servidor está iniciando, pode levar até 1 minuto…")
            }

            try {
                val resposta = RetrofitClient.api.login(LoginRequest(email, senha))
                val dados = resposta.body()

                if (resposta.isSuccessful && dados != null) {
                    Sessao.salvar(dados.token, dados.nome ?: "", email, dados.role)
                    abrirArea()
                } else if (resposta.code() == 401 || resposta.code() == 400) {
                    mostrarMensagem("E-mail e/ou senha incorretos.")
                } else {
                    mostrarMensagem("Erro no servidor (código ${resposta.code()}).")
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

    private fun abrirArea() {
        startActivity(Intent(this, areaDaSessao()))
        finish()
    }

    private fun mostrarCarregando(carregando: Boolean) {
        btnEntrar.isEnabled = !carregando
        btnEntrar.text = if (carregando) "ENTRANDO..." else "ENTRAR"
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
