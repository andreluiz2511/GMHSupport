package com.example.gmhsupport

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class AjudaActivity : AppCompatActivity() {

    private val perguntas by lazy {
        listOf(
            "Como escolher a prioridade?" to
                    "Escolha pelo impacto no seu trabalho:\n" +
                    "• Crítica: ninguém consegue trabalhar (sistema fora do ar, sem internet no setor).\n" +
                    "• Alta: você está parado, mas há alternativa temporária.\n" +
                    "• Média: atrapalha, mas dá para continuar.\n" +
                    "• Baixa: dúvidas, pedidos e melhorias.\n\n" +
                    "Prazos de solução: Crítica ${prazoHoras("urgente")}h · Alta ${prazoHoras("alta")}h · " +
                    "Média ${prazoHoras("media")}h · Baixa ${prazoHoras("baixa")}h.",

            "Quanto tempo até um técnico assumir?" to
                    "Os chamados são atendidos pela ordem de prioridade e de abertura. " +
                    "Quando um técnico assumir, o nome dele aparece no detalhe do chamado e o status muda para \"Em atendimento\".",

            "Posso editar um chamado depois de aberto?" to
                    "O título e a descrição não mudam depois de abertos, mas você pode complementar: " +
                    "abra o chamado e toque em RESPONDER. A mensagem fica no histórico e o técnico vê na hora.",

            "Como é calculado o valor?" to
                    "O valor aparece antes de você abrir o chamado e tem três partes:\n" +
                    "• Serviço: o preço do problema escolhido (ex.: \"Notebook não liga\").\n" +
                    "• Prioridade: Média +20%, Alta +50%, Crítica +100% sobre o serviço.\n" +
                    "• Deslocamento: R$ 1,50 por km em linha reta a partir do SENAC Jurubatuba, com os 5 primeiros km grátis. " +
                    "Atendemos até 40 km.",

            "Como funciona o pagamento?" to
                    "O pagamento é feito na abertura do chamado, como num app de delivery: Pix ou um cartão salvo em " +
                    "Perfil > Meus cartões (crédito em até 6x). No Pix, o chamado entra na fila assim que o pagamento é " +
                    "confirmado. Se você cancelar, o valor pago é estornado.",

            "Por que preciso informar a localização?" to
                    "É para o técnico saber aonde ir e para calcular o deslocamento. Toque em \"Usar minha localização\" " +
                    "(o celular pede permissão) ou digite o endereço e toque no ✓. Use o complemento para sala, andar ou nome do local.",

            "O técnico pediu um valor adicional. E agora?" to
                    "Acontece quando o serviço é maior ou diferente do que foi pedido. O atendimento fica pausado até você responder: " +
                    "ACEITAR E PAGAR (o técnico continua) ou RECUSAR. Se recusar, o técnico decide se continua pelo valor original " +
                    "ou se cancela; nesse caso você recebe de volta tudo o que pagou.",

            "Para que serve o código de confirmação?" to
                    "Quando o técnico termina, um código de 6 números aparece no detalhe do chamado no seu app. Fale o código para ele: " +
                    "é assim que você confirma que o serviço foi feito. Só depois disso o chamado é concluído e o técnico recebe. " +
                    "O código vale 30 minutos.",

            "Como envio fotos ou prints?" to
                    "O envio de anexos ainda não está disponível. Por enquanto, descreva o que aparece na tela " +
                    "(mensagem de erro, código, onde acontece) e o técnico pede mais detalhes se precisar.",

            "O problema voltou depois de resolvido. E agora?" to
                    "Abra um novo chamado e cite o número do anterior na descrição (ex.: \"mesmo problema do #012\"). " +
                    "Assim o técnico já vê o que foi feito da última vez.",

            "Os técnicos são verificados?" to
                    "Sim. Todo técnico se cadastra com CPF válido e envia a certidão de antecedentes criminais. " +
                    "A administração confere os documentos antes de liberar o acesso aos chamados.",

            "Como altero minha senha?" to
                    "Vá em Perfil > Alterar senha. Você vai precisar da senha atual. " +
                    "Se esqueceu a senha, fale com o suporte da sua empresa para redefinir."
        )
    }

    private val itens = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prepararTela(R.layout.activity_ajuda)

        val lista = findViewById<LinearLayout>(R.id.listaFaq)
        perguntas.forEachIndexed { indice, (pergunta, resposta) ->
            val item = layoutInflater.inflate(R.layout.item_faq, lista, false)
            item.findViewById<TextView>(R.id.tvPergunta).text = pergunta
            item.findViewById<TextView>(R.id.tvResposta).text = resposta
            item.findViewById<View>(R.id.cabecalhoFaq).setOnClickListener { alternar(indice) }
            lista.addView(item)
            itens.add(item)
        }
        alternar(0)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnVoltarInicio).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnAbrirChamado).setOnClickListener {
            startActivity(Intent(this, NovoChamadoActivity::class.java))
            finish()
        }
    }

    private fun alternar(indice: Int) {
        itens.forEachIndexed { i, item ->
            val resposta = item.findViewById<TextView>(R.id.tvResposta)
            val abrir = i == indice && resposta.visibility != View.VISIBLE
            resposta.visibility = if (abrir) View.VISIBLE else View.GONE
            item.findViewById<ImageView>(R.id.imgSeta).rotation = if (abrir) 180f else 0f
        }
    }
}
