package com.du0ngvanba0.magiconlinemod.core

import android.content.Context

object AppHolder {
    @Volatile
    private var catalogInstance: AssetCatalog? = null

    fun catalog(context: Context): AssetCatalog {
        val cur = catalogInstance
        if (cur != null) return cur
        return synchronized(this) {
            catalogInstance ?: AssetCatalog(context.applicationContext).also {
                catalogInstance = it
            }
        }
    }
}
