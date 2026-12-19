package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.account.OceansSupabase
import com.mochyy.mochymusic.utils.dataStore
import com.music.innertube.models.ArtistItem
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject

internal fun tastePendingKey(user: String) = booleanPreferencesKey("oceans_taste_pending_$user")

/** Keep a local copy; only explicit local edits or a first migration are uploaded. */
internal object OceansTasteSync {
    suspend fun sync(context: Context, session: OceansSupabase.Session): Boolean {
        val store = context.applicationContext.dataStore
        val user = session.userId
        val snapshot = store.data.first()
        val local = readOceansTaste(snapshot, user)
        val pending = snapshot[tastePendingKey(user)] == true
        if (local.complete && !local.canSync) return false
        val remote = OceansSupabase.readTaste(session.access)
        if (local.complete && (pending || remote == JsonNull)) {
            val artists = tasteJson.encodeToString(local.artists)
            val genres = tasteJson.encodeToString(local.genres)
            OceansSupabase.saveTaste(session.access, artists, genres)
            store.edit { prefs ->
                // Do not acknowledge a newer edit made during the network request.
                if (prefs[artistKey(user)] == snapshot[artistKey(user)] &&
                    prefs[genreKey(user)] == snapshot[genreKey(user)]) {
                    prefs.remove(tastePendingKey(user))
                }
            }
        } else if (remote != JsonNull && !pending) {
            val data = remote.jsonObject
            val artists = tasteJson.decodeFromString<List<ArtistItem>>(data.getValue("artists").toString())
            val genres = tasteJson.decodeFromString<List<String>>(data.getValue("genres").toString())
            check(OceansTaste(artists, genres).complete)
            store.edit { prefs ->
                if (prefs[tastePendingKey(user)] != true &&
                    prefs[artistKey(user)] == snapshot[artistKey(user)] &&
                    prefs[genreKey(user)] == snapshot[genreKey(user)]) {
                    prefs[artistKey(user)] = tasteJson.encodeToString(artists)
                    prefs[genreKey(user)] = tasteJson.encodeToString(genres)
                }
            }
        }
        return true
    }
}
