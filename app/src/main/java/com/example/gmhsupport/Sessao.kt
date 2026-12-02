package com.example.gmhsupport

import android.content.Context
import android.content.SharedPreferences

object Sessao {

    private lateinit var prefs: SharedPreferences

    fun iniciar(context: Context) {
        prefs = context.getSharedPreferences("gmh_sessao", Context.MODE_PRIVATE)
    }

    val token: String? get() = prefs.getString("token", null)
    val nome: String get() = prefs.getString("nome", "") ?: ""
    val email: String get() = prefs.getString("email", "") ?: ""
    val role: String get() = prefs.getString("role", "") ?: ""

    val estaLogado: Boolean get() = token != null
    val ehTecnico: Boolean get() = role == "ROLE_TECNICO"
    val ehTecnicoPendente: Boolean get() = role == "ROLE_TECNICO_PENDENTE"
    val ehAdmin: Boolean get() = role == "ROLE_ADMIN"

    fun salvar(token: String, nome: String, email: String, role: String) {
        prefs.edit()
            .putString("token", token)
            .putString("nome", nome)
            .putString("email", email)
            .putString("role", role)
            .apply()
    }

    fun atualizarNome(nome: String) {
        prefs.edit().putString("nome", nome).apply()
    }

    fun atualizarRole(role: String) {
        prefs.edit().putString("role", role).apply()
    }

    fun sair() {
        prefs.edit().clear().apply()
    }
}
