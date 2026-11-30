package com.alex.calmblocks.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/** Unknown keys are ignored, unknown enum values and missing keys fall back to the defaults. */
internal val StoreJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
}

/** `filesDir/datastore/<name>` — the folder the backup rules refer to. */
internal fun storeFile(context: Context, name: String): File =
    File(context.applicationContext.filesDir, "datastore/$name").also { it.parentFile?.mkdirs() }

private class JsonSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        StoreJson.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: IllegalArgumentException) { // SerializationException is one
        throw CorruptionException("Unreadable store", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(StoreJson.encodeToString(serializer, t).encodeToByteArray())
    }
}

/** A DataStore holding one JSON document; a corrupt file is replaced by [default]. */
internal fun <T> jsonDataStore(context: Context, name: String, serializer: KSerializer<T>, default: T): DataStore<T> =
    DataStoreFactory.create(
        serializer = JsonSerializer(serializer, default),
        corruptionHandler = ReplaceFileCorruptionHandler { default },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { storeFile(context, name) },
    )
