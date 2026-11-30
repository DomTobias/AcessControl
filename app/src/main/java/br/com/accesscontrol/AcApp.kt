package br.com.accesscontrol

import android.app.Application
import android.content.Context
import br.com.accesscontrol.di.AppGraph
import br.com.accesscontrol.diag.AcLog

class AcApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        AcLog.init(this)
        graph = AppGraph(this)   // só referências preguiçosas — nada pesado aqui
    }

    companion object {
        @Volatile private var instance: AcApp? = null
        fun graph(context: Context): AppGraph = (context.applicationContext as AcApp).graph
        fun graphOrNull(): AppGraph? = instance?.graph
    }
}
