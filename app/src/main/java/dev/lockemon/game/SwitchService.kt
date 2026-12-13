package dev.lockemon.game

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val RUN = IBinder.FIRST_CALL_TRANSACTION
private const val MAX_RESULT = 1025

private inline fun IBinder.sendBytes(bytes: ByteArray, extra: Parcel.() -> Unit) {
    val parcel = Parcel.obtain()
    try {
        parcel.writeInt(bytes.size)
        parcel.writeByteArray(bytes)
        parcel.extra()
        if (!transact(RUN, parcel, null, IBinder.FLAG_ONEWAY)) throw RemoteException("Switch IPC")
    } finally {
        parcel.recycle()
    }
}

private fun Parcel.readBounded(limit: Int): ByteArray {
    val length = readInt()
    require(length in 1..limit)
    return ByteArray(length).also { readByteArray(it) }
}

class SwitchService : Service() {
    private external fun runNro(image: ByteArray): ByteArray

    // A one-way call runs on a Binder thread in the isolated process.
    override fun onBind(intent: Intent): IBinder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != RUN) return super.onTransact(code, data, reply, flags)
            val image = data.readBounded(NRO_LIMIT)
            val callback = requireNotNull(data.readStrongBinder())
            try {
                System.loadLibrary("lockemon_nro")
                callback.sendBytes(runNro(image)) {}
            } catch (_: UnsatisfiedLinkError) {
                callback.sendBytes(byteArrayOf(5)) {}
            } catch (_: RemoteException) {
                // The caller has left the console.
            }
            return true
        }
    }
}

// Android denies isolated UIDs access to /dev/mali0. Keep this probe independent
// of the guest: the graphics library accepts no parameters and never loads Unicorn.
private object SwitchGraphics {
    private external fun probeVulkan(): Int
    fun check(): String {
        val version = try {
            System.loadLibrary("lockemon_graphics")
            probeVulkan()
        } catch (_: UnsatisfiedLinkError) {
            0
        }
        return if (version == 0) "Vulkan no disponible en Lockemon."
        else "Vulkan ${version ushr 22}.${(version ushr 12) and 1023} · cola gráfica verificada"
    }
}

internal suspend fun Context.runSwitch(image: ByteArray, diagnostic: Boolean): String {
    val output = isolatedNro(image)
    return if (diagnostic) output + "\n" + withContext(Dispatchers.IO) { SwitchGraphics.check() } else output
}

private suspend fun Context.isolatedNro(image: ByteArray): String {
    val result = CompletableDeferred<String>()
    // Never unmarshal a Bundle or Parcelable from guest-controlled code.
    val callback = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != RUN || !result.isActive) return false
            val text = try {
                describeNro(data.readBounded(MAX_RESULT))
            } catch (_: RuntimeException) {
                "Respuesta de Switch inválida."
            }
            result.complete(text)
            return true
        }
    }
    val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            if (!result.isActive) return
            try {
                binder.sendBytes(image) {
                    writeStrongBinder(callback)
                }
            } catch (_: RemoteException) {
                result.complete("No se pudo enviar el NRO.")
            }
        }
        override fun onServiceDisconnected(name: ComponentName) {
            result.complete("Se interrumpió el proceso de Switch.")
        }
    }
    check(bindService(Intent(this, SwitchService::class.java), connection, Context.BIND_AUTO_CREATE))
    return try {
        withTimeoutOrNull(5000) { result.await() } ?: "El motor de Switch no respondió."
    } finally {
        result.cancel()
        unbindService(connection)
    }
}
