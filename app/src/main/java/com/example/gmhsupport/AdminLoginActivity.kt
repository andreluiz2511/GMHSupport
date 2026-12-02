package com.example.gmhsupport

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

class AdminLoginActivity : AppCompatActivity() {

    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilSenha: TextInputLayout
    private lateinit var tilCodigo: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var etSenha: TextInputEditText
    private lateinit var etCodigo: TextInputEditText
    private lateinit var btnContinuar: MaterialButton
    private lateinit var btnConfirmar: MaterialButton

    private var tokenTemporario: String? = null
    private var otpauthUrl: String? = null
    private var segredo: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        prepararTela(R.layout.activity_admin_login)

        tilEmail = findViewById(R.id.tilEmail)
        tilSenha = findViewById(R.id.tilSenha)
        tilCodigo = findViewById(R.id.tilCodigo)
        etEmail = findViewById(R.id.etEmail)
        etSenha = findViewById(R.id.etSenha)
        etCodigo = findViewById(R.id.etCodigo)
        btnContinuar = findViewById(R.id.btnContinuar)
        btnConfirmar = findViewById(R.id.btnConfirmar)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        btnContinuar.setOnClickListener { etapaSenha() }
        btnConfirmar.setOnClickListener { etapaCodigo() }
        findViewById<View>(R.id.btnTrocarConta).setOnClickListener { mostrarEtapaSenha() }
        findViewById<View>(R.id.btnAbrirAuthenticator).setOnClickListener { abrirAuthenticator() }
        findViewById<View>(R.id.btnCopiarSegredo).setOnClickListener { copiarSegredo() }
    }

    private fun etapaSenha() {
        val email = etEmail.text.toString().trim().lowercase()
        val senha = etSenha.text.toString()
        tilEmail.error = null
        tilSenha.error = null
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { tilEmail.error = "E-mail inválido"; return }
        if (senha.isEmpty()) { tilSenha.error = "Informe a senha"; return }

        carregando(btnContinuar, true, "CONTINUAR")
        lifecycleScope.launch {
            val aviso = launch {
                delay(5000)
                mostrarMensagem("O servidor está iniciando, pode levar até 1 minuto…")
            }
            try {
                val resposta = RetrofitClient.api.adminLogin(AdminLoginRequest(email, senha))
                val dados = resposta.body()
                if (resposta.isSuccessful && dados != null) {
                    tokenTemporario = dados.tokenTemporario
                    mostrarEtapaCodigo(dados)
                } else {
                    mostrarMensagem(mensagemErro(resposta, "E-mail e/ou senha incorretos."))
                }
            } catch (e: IOException) {
                mostrarMensagem("Não foi possível conectar ao servidor.")
            } finally {
                aviso.cancel()
                carregando(btnContinuar, false, "CONTINUAR")
            }
        }
    }

    private fun mostrarEtapaCodigo(dados: AdminLoginResponse) {
        findViewById<View>(R.id.painelSenha).visibility = View.GONE
        findViewById<View>(R.id.painelCodigo).visibility = View.VISIBLE
        val configurar = dados.configurar == true
        findViewById<View>(R.id.painelConfigurar).visibility = if (configurar) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvTitulo).text = if (configurar) "Ativar verificação" else "Verificação"

        if (configurar) {
            otpauthUrl = dados.otpauthUrl
            segredo = dados.segredo
            findViewById<TextView>(R.id.tvSegredo).text = dados.segredo?.chunked(4)?.joinToString(" ") ?: ""
            dados.otpauthUrl?.let { url ->
                gerarQrCode(url)?.let { findViewById<ImageView>(R.id.ivQr).setImageBitmap(it) }
            }
        }
        etCodigo.setText("")
        tilCodigo.error = null
        etCodigo.requestFocus()
    }

    private fun mostrarEtapaSenha() {
        tokenTemporario = null
        otpauthUrl = null
        segredo = null
        findViewById<View>(R.id.painelCodigo).visibility = View.GONE
        findViewById<View>(R.id.painelSenha).visibility = View.VISIBLE
        findViewById<TextView>(R.id.tvTitulo).text = "Administrador"
        etSenha.setText("")
    }

    private fun etapaCodigo() {
        val token = tokenTemporario ?: return mostrarEtapaSenha()
        val codigo = etCodigo.text.toString().trim()
        tilCodigo.error = null
        if (!codigo.matches(Regex("\\d{6}"))) { tilCodigo.error = "O código tem 6 números"; return }

        carregando(btnConfirmar, true, "ENTRAR")
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.adminVerificar(AdminVerificarRequest(token, codigo))
                val dados = resposta.body()
                if (resposta.isSuccessful && dados != null) {
                    Sessao.salvar(dados.token, dados.nome ?: "Administrador", etEmail.text.toString().trim().lowercase(), dados.role)
                    val intent = Intent(this@AdminLoginActivity, AdminActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    return@launch
                }
                val erro = mensagemErro(resposta, "Código incorreto.")
                tilCodigo.error = erro
                if (erro.contains("senha de novo", true) || resposta.code() == 423) {
                    mostrarMensagem(erro)
                    mostrarEtapaSenha()
                }
            } catch (e: IOException) {
                mostrarMensagem("Não foi possível conectar ao servidor.")
            } finally {
                carregando(btnConfirmar, false, "ENTRAR")
            }
        }
    }

    private fun abrirAuthenticator() {
        val url = otpauthUrl ?: return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            mostrarMensagem("Instale o Google Authenticator e tente de novo.")
            try {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.google.android.apps.authenticator2")))
            } catch (e2: ActivityNotFoundException) {
            }
        }
    }

    private fun copiarSegredo() {
        val texto = segredo ?: return
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Chave do Authenticator", texto))
        Toast.makeText(this, "Chave copiada", Toast.LENGTH_SHORT).show()
    }

    private fun carregando(botao: MaterialButton, sim: Boolean, texto: String) {
        botao.isEnabled = !sim
        botao.text = if (sim) "AGUARDE..." else texto
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
