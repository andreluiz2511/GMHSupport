package com.example.gmhsupport

fun areaDaSessao(): Class<*> = when {
    Sessao.ehAdmin -> AdminActivity::class.java
    Sessao.ehTecnico -> TecnicoActivity::class.java
    Sessao.ehTecnicoPendente -> CadastroAnaliseActivity::class.java
    else -> ClienteActivity::class.java
}
