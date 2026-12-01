package com.bookorbit.feature.bookdetail

import android.content.Context
import com.bookorbit.core.model.AppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class RatingCapabilitiesStore
@Inject
constructor(@ApplicationContext context: Context, private val json: Json) {
    private val prefs = context.getSharedPreferences("rating_capabilities", Context.MODE_PRIVATE)

    private fun key(owner: Pair<String, Int>) =
        MessageDigest.getInstance("SHA-256")
            .digest("${owner.first}\n${owner.second}".toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun load(owner: Pair<String, Int>): AppInfo? =
        prefs.getString(key(owner), null)?.let {
            runCatching { json.decodeFromString<AppInfo>(it) }.getOrNull()
        }

    fun save(owner: Pair<String, Int>, info: AppInfo) {
        check(prefs.edit().putString(key(owner), json.encodeToString(info)).commit())
    }
}
