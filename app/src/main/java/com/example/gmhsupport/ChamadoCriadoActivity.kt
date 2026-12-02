package com.example.gmhsupport

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class ChamadoCriadoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TITULO = "titulo"
        const val EXTRA_CATEGORIA = "categoria"
        const val EXTRA_PRIORIDADE = "prioridade"
        const val EXTRA_ABERTURA = "abertura"
        const val EXTRA_PAGAMENTO = "pagamento"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_chamado_criado)

        val id = intent.getLongExtra(EXTRA_ID, 0L)
        val prioridade = intent.getStringExtra(EXTRA_PRIORIDADE)
        val abertura = intent.getStringExtra(EXTRA_ABERTURA)

        findViewById<TextView>(R.id.tvId).text = "#%02d".format(id)
        findViewById<TextView>(R.id.tvTitulo).text = intent.getStringExtra(EXTRA_TITULO)
        findViewById<TextView>(R.id.tvCategoria).text = intent.getStringExtra(EXTRA_CATEGORIA) ?: "—"

        val tvPrioridade = findViewById<TextView>(R.id.tvPrioridade)
        tvPrioridade.text = nomePrioridade(prioridade)
        tvPrioridade.setTextColor(Color.parseColor(corPrioridadeHex(prioridade)))

        val prazo = vencimento(abertura, prioridade)
            ?: java.util.Date(System.currentTimeMillis() + prazoHoras(prioridade) * 3_600_000L)
        findViewById<TextView>(R.id.tvPrazo).text = dataCurta(prazo, "até ")

        findViewById<TextView>(R.id.tvPagamento).text =
            intent.getStringExtra(EXTRA_PAGAMENTO)?.let { "$it · pago" } ?: "Pago"

        findViewById<View>(R.id.btnFechar).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnInicio).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btnVerChamado).setOnClickListener {
            val intent = Intent(this, DetalheChamadoActivity::class.java)
            intent.putExtra(DetalheChamadoActivity.EXTRA_ID, id)
            startActivity(intent)
            finish()
        }
    }
}
