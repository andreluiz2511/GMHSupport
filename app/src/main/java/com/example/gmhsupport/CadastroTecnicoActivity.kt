package com.example.gmhsupport

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

class CadastroTecnicoActivity : AppCompatActivity() {

    private val especialidadesPadrao = listOf(
        "Hardware", "Software", "Rede e internet", "Impressoras e scanners", "Celulares e tablets",
        "Periféricos e acessórios", "Segurança e vírus", "E-mail, contas e nuvem"
    )

    private lateinit var tilNome: TextInputLayout
    private lateinit var tilCpf: TextInputLayout
    private lateinit var tilNascimento: TextInputLayout
    private lateinit var tilCelular: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilSenha: TextInputLayout
    private lateinit var tilPix: TextInputLayout
    private lateinit var etNome: TextInputEditText
    private lateinit var etCpf: TextInputEditText
    private lateinit var etNascimento: TextInputEditText
    private lateinit var etCelular: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etSenha: TextInputEditText
    private lateinit var etPix: TextInputEditText
    private lateinit var chips: ChipGroup
    private lateinit var tvErroEspecialidades: TextView
    private lateinit var tvArquivo: TextView
    private lateinit var tvErroArquivo: TextView
    private lateinit var cbTermos: MaterialCheckBox
    private lateinit var btnEnviar: MaterialButton

    private var arquivo: ArquivoEscolhido? = null
    private var enviando = false

    private val escolherArquivo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lerCertidao(uri)
            .onSuccess {
                arquivo = it
                tvArquivo.text = "${it.nome}\n${tamanhoTexto(it.bytes.size.toLong())}"
                tvArquivo.setTextColor(getColor(R.color.gmh_text))
                tvErroArquivo.visibility = View.GONE
            }
            .onFailure { mostrarErroArquivo(it.message ?: "Arquivo inválido.") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_cadastro_tecnico)

        tilNome = findViewById(R.id.tilNome)
        tilCpf = findViewById(R.id.tilCpf)
        tilNascimento = findViewById(R.id.tilNascimento)
        tilCelular = findViewById(R.id.tilCelular)
        tilEmail = findViewById(R.id.tilEmail)
        tilSenha = findViewById(R.id.tilSenha)
        tilPix = findViewById(R.id.tilPix)
        etNome = findViewById(R.id.etNome)
        etCpf = findViewById(R.id.etCpf)
        etNascimento = findViewById(R.id.etNascimento)
        etCelular = findViewById(R.id.etCelular)
        etEmail = findViewById(R.id.etEmail)
        etSenha = findViewById(R.id.etSenha)
        etPix = findViewById(R.id.etPix)
        chips = findViewById(R.id.chipsEspecialidades)
        tvErroEspecialidades = findViewById(R.id.tvErroEspecialidades)
        tvArquivo = findViewById(R.id.tvArquivo)
        tvErroArquivo = findViewById(R.id.tvErroArquivo)
        cbTermos = findViewById(R.id.cbTermos)
        btnEnviar = findViewById(R.id.btnEnviar)

        etCpf.aplicarMascaraCpf()
        etNascimento.aplicarMascaraData()
        etCelular.aplicarMascaraTelefone()

        cbTermos.text = HtmlCompat.fromHtml(
            "Li e aceito os <font color='#5980A6'>termos de uso</font> e autorizo o tratamento do meu CPF " +
                    "e da certidão de antecedentes para a análise do cadastro, conforme a " +
                    "<font color='#5980A6'>LGPD</font>. Os documentos só são vistos pela administração.",
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        val tvJaTenho = findViewById<TextView>(R.id.tvJaTenhoConta)
        tvJaTenho.text = HtmlCompat.fromHtml(
            "Já se cadastrou? <b><font color='#5980A6'>ENTRAR</font></b>", HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        tvJaTenho.setOnClickListener { finish() }
        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }

        findViewById<View>(R.id.btnEscolherArquivo).setOnClickListener { escolherArquivo.launch(TIPOS_CERTIDAO) }
        findViewById<View>(R.id.cardArquivo).setOnClickListener { escolherArquivo.launch(TIPOS_CERTIDAO) }
        btnEnviar.setOnClickListener { enviar() }

        mostrarEspecialidades(especialidadesPadrao)
        carregarEspecialidades()
    }

    private fun carregarEspecialidades() {
        lifecycleScope.launch {
            try {
                val resposta = RetrofitClient.api.categoriasCompletas()
                val nomes = resposta.body()
                    ?.filter { it.valorFixo != true && !it.nome.equals("Outros", ignoreCase = true) }
                    ?.map { it.nome }
                if (resposta.isSuccessful && !nomes.isNullOrEmpty()) mostrarEspecialidades(nomes)
            } catch (e: IOException) {
            }
        }
    }

    private fun mostrarEspecialidades(nomes: List<String>) {
        val marcadas = especialidadesMarcadas().toSet()
        chips.removeAllViews()
        nomes.forEach { nome ->
            val chip = criarChip(this, nome)
            chip.isChecked = nome in marcadas
            chip.setOnCheckedChangeListener { _, _ -> tvErroEspecialidades.visibility = View.GONE }
            chips.addView(chip)
        }
    }

    private fun especialidadesMarcadas(): List<String> =
        (0 until chips.childCount).map { chips.getChildAt(it) as Chip }.filter { it.isChecked }.map { it.text.toString() }

    private fun enviar() {
        if (enviando) return
        listOf(tilNome, tilCpf, tilNascimento, tilCelular, tilEmail, tilSenha, tilPix).forEach { it.error = null }
        tvErroEspecialidades.visibility = View.GONE

        val nome = etNome.text.toString().trim()
        val cpf = etCpf.text.toString().filter { it.isDigit() }
        val nascimento = dataParaIso(etNascimento.text.toString())
        val celular = etCelular.text.toString().trim()
        val email = etEmail.text.toString().trim().lowercase()
        val senha = etSenha.text.toString()
        val pix = etPix.text.toString().trim()
        val especialidades = especialidadesMarcadas()

        when {
            nome.length < 3 || !nome.contains(" ") -> return erro(tilNome, "Informe nome e sobrenome")
            !cpfValido(cpf) -> return erro(tilCpf, "CPF inválido")
            nascimento == null -> return erro(tilNascimento, "Data inválida")
            (idadeDe(nascimento!!) ?: 0) < 18 -> return erro(tilNascimento, "É preciso ter 18 anos ou mais")
            celular.count { it.isDigit() } < 10 -> return erro(tilCelular, "Celular incompleto")
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> return erro(tilEmail, "E-mail inválido")
            senha.length < 6 -> return erro(tilSenha, "Mínimo 6 caracteres")
        }
        if (especialidades.isEmpty()) {
            tvErroEspecialidades.visibility = View.VISIBLE
            return
        }
        if (pix.length < 5) return erro(tilPix, "Informe a chave Pix")
        val certidao = arquivo ?: return mostrarErroArquivo("Anexe a certidão de antecedentes criminais.")
        if (!cbTermos.isChecked) return mostrarMensagem("Aceite os termos para continuar.")

        val dados = TecnicoCadastroRequest(
            nome = nome, email = email, senha = senha, cpf = cpf, telefone = celular,
            dataNascimento = nascimento!!, especialidades = especialidades, chavePix = pix, aceitouTermos = true
        )

        enviando = true
        btnEnviar.isEnabled = false
        btnEnviar.text = "ENVIANDO..."
        lifecycleScope.launch {
            val aviso = launch {
                delay(5000)
                mostrarMensagem("O servidor está iniciando, pode levar até 1 minuto…")
            }
            try {
                val resposta = RetrofitClient.api.cadastrarTecnico(jsonParte(dados), certidao.comoParte())
                if (resposta.isSuccessful) {
                    entrar(email, senha)
                    return@launch
                }
                val mensagem = when (resposta.code()) {
                    413 -> "O arquivo é grande demais (máximo 5 MB)."
                    else -> mensagemErro(resposta, "Não foi possível enviar o cadastro.")
                }
                mostrarMensagem(mensagem)
            } catch (e: IOException) {
                mostrarMensagem("Sem conexão com o servidor. Verifique sua internet.")
            } finally {
                aviso.cancel()
                enviando = false
                btnEnviar.isEnabled = true
                btnEnviar.text = "ENVIAR PARA ANÁLISE"
            }
        }
    }

    private suspend fun entrar(email: String, senha: String) {
        try {
            val resposta = RetrofitClient.api.login(LoginRequest(email, senha))
            val dados = resposta.body()
            if (resposta.isSuccessful && dados != null) {
                Sessao.salvar(dados.token, dados.nome ?: "", email, dados.role)
                val intent = Intent(this, areaDaSessao())
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                return
            }
        } catch (e: IOException) {
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Cadastro enviado!")
            .setMessage("Seu cadastro está em análise. Entre com seu e-mail e senha para acompanhar.")
            .setPositiveButton("OK") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    private fun erro(campo: TextInputLayout, mensagem: String) {
        campo.error = mensagem
        campo.requestFocus()
    }

    private fun mostrarErroArquivo(mensagem: String) {
        tvErroArquivo.text = mensagem
        tvErroArquivo.visibility = View.VISIBLE
    }

    private fun mostrarMensagem(mensagem: String) {
        Snackbar.make(findViewById(R.id.main), mensagem, Snackbar.LENGTH_LONG).show()
    }
}
