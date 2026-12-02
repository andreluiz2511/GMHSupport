package com.example.gmhsupport

import android.app.Application

class GmhApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instancia = this
        Sessao.iniciar(this)
    }

    companion object {
        lateinit var instancia: GmhApp
            private set
    }
}
