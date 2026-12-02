package com.example.gmhsupport

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class TecnicoActivity : AppCompatActivity() {

    companion object {
        var meuId: Long? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_tecnico)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(barras.left, barras.top, barras.right, 0)
            insets
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        bottomNav.isItemActiveIndicatorEnabled = false
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_fila -> { abrir(FilaFragment()); true }
                R.id.nav_atendimentos -> { abrir(AtendimentosFragment()); true }
                R.id.nav_perfil_tecnico -> { abrir(PerfilTecnicoFragment()); true }
                else -> false
            }
        }

        if (savedInstanceState == null) {
            meuId = null
            abrir(FilaFragment())
        }
    }

    private fun abrir(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}

suspend fun garantirMeuIdTecnico(): Long? {
    if (TecnicoActivity.meuId == null) {
        try {
            val resposta = RetrofitClient.api.tecnicoMe()
            if (resposta.isSuccessful) TecnicoActivity.meuId = resposta.body()?.id
        } catch (e: Exception) {
        }
    }
    return TecnicoActivity.meuId
}

fun criarCardChamadoTecnico(inflater: LayoutInflater, lista: LinearLayout, c: ChamadoResponse): View {
    val card = inflater.inflate(R.layout.item_chamado, lista, false)
    card.findViewById<TextView>(R.id.tvId).text = "#%02d".format(c.id)
    card.findViewById<TextView>(R.id.tvTitulo).text = c.titulo

    val tvStatus = card.findViewById<TextView>(R.id.tvStatus)
    val cor = corStatus(c.statusId)
    tvStatus.text = nomeStatus(c.statusId)
    tvStatus.setTextColor(cor)
    tvStatus.background = fundoEtiqueta(lista.context, cor)

    val prioridade = "<font color='${corPrioridadeHex(c.prioridade)}'>${nomePrioridade(c.prioridade)}</font>"
    val categoria = c.subcategoriaNome ?: c.categoriaNome ?: "Sem categoria"
    val cliente = c.usuarioNome ?: "Cliente"
    card.findViewById<TextView>(R.id.tvInfo).text = HtmlCompat.fromHtml(
        "$prioridade  |  $categoria  |  $cliente · ${tempoRelativo(c.dataAbertura)}" +
            (c.valor?.let { "  |  ${dinheiro(it)}" } ?: "") +
            (c.distanciaKm?.let { "  |  ${kmTexto(it)}" } ?: ""),
        HtmlCompat.FROM_HTML_MODE_LEGACY
    )

    if (c.prioridade == "urgente") {
        card.findViewById<View>(R.id.faixaCritico).visibility = View.VISIBLE
    }
    return card
}
