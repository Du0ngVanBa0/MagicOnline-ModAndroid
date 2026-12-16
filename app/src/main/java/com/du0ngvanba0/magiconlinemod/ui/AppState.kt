package com.du0ngvanba0.magiconlinemod.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.du0ngvanba0.magiconlinemod.core.AppNotification
import com.du0ngvanba0.magiconlinemod.core.DropItemEntry
import com.du0ngvanba0.magiconlinemod.core.HeroGroup
import com.du0ngvanba0.magiconlinemod.core.RemoteSync
import com.du0ngvanba0.magiconlinemod.core.UpdateReleaseInfo
import java.io.File

enum class Tab { ASSETS, BGM, DATABASE, EXPORT }

class EditorArgs(
    val name: String,
    val star: Int,
    val minStar: Int,
    val category: String,
    val primaryHash: String,
    val altHash: String,
    val primaryW: Int,
    val primaryH: Int,
    val altW: Int,
    val altH: Int
)

sealed interface Screen {
    class Editor(val args: EditorArgs) : Screen
    class Gallery(val pickMode: Boolean, val hint: String, val onPick: ((File?, File?) -> Unit)?) : Screen
    class DropDetail(val entry: DropItemEntry) : Screen
    class HeroDetail(val group: HeroGroup) : Screen
}

/** Single source of UI state shared by every screen. */
class AppState(private val ctx: Context) {
    var tab by mutableStateOf(Tab.ASSETS)
    val stack = mutableStateListOf<Screen>()

    /** Incremented whenever a custom asset is saved/restored so lists & thumbnails refresh. */
    var modVersion by mutableIntStateOf(0)
        private set

    var notifications by mutableStateOf<List<AppNotification>>(emptyList())
    var readIds by mutableStateOf<Set<String>>(emptySet())
    var showNotifications by mutableStateOf(false)
    var updateInfo by mutableStateOf<UpdateReleaseInfo?>(null)

    val unreadCount: Int get() = notifications.count { !readIds.contains(it.id) }

    fun bumpMods() {
        modVersion++
    }

    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    fun reloadReadIds() {
        readIds = RemoteSync.getReadNotificationIds(ctx)
    }

    fun setRead(id: String, read: Boolean) {
        RemoteSync.setNotificationRead(ctx, id, read)
        reloadReadIds()
    }

    fun markAllRead() {
        RemoteSync.markAllNotificationsRead(ctx, notifications)
        reloadReadIds()
    }
}
