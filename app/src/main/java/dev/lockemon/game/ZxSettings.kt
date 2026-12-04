package dev.lockemon.game

import com.dabomstew.pkrandom.FileFunctions
import com.dabomstew.pkrandom.Randomizer
import com.dabomstew.pkrandom.Settings
import com.dabomstew.pkrandom.Version
import com.dabomstew.pkrandom.romhandlers.Gen3RomHandler
import com.dabomstew.pkrandom.pokemon.ExpCurve
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.PrintStream
import java.util.Base64
import java.util.Locale
import java.util.Random
import java.util.ResourceBundle

internal object ZxSettings {
    private const val ROM_NAME = "Emerald (S)"
    private const val MAX_SETTINGS_LENGTH = 1024

    fun blank() = Settings().apply {
        setRomName(ROM_NAME)
        setSelectedEXPCurve(ExpCurve.MEDIUM_FAST)
        setCustomStarters(intArrayOf(252, 255, 258))
        setUpdateMovesToGeneration(8)
        setUpdateBaseStatsToGeneration(8)
        setMinimumCatchRateLevel(1)
        setGuaranteedMoveCount(2)
        setTrainersForceFullyEvolvedLevel(50)
    }

    fun decode(encoded: String): Settings {
        require(encoded.length in 1..MAX_SETTINGS_LENGTH) { "Ajustes ZX demasiado largos." }
        val bytes = Base64.getDecoder().decode(encoded)
        val dataLength = Settings.LENGTH_OF_SETTINGS_DATA
        require(bytes.size >= dataLength + 9 && bytes.size == dataLength + 9 + (bytes[dataLength].toInt() and 0xff)) {
            "Los ajustes ZX están incompletos."
        }
        val settings = Settings.fromString(encoded)
        require(settings.romName == ROM_NAME) { "El preset debe ser de Pokémon Esmeralda en español." }
        return settings
    }

    fun read(input: InputStream): Settings = DataInputStream(input).use {
        require(it.readInt() == Version.VERSION) { "Guarda el preset con Universal Pokémon Randomizer ZX 4.6.1." }
        val length = it.readInt()
        require(length in 1..MAX_SETTINGS_LENGTH) { "El archivo de ajustes no es válido." }
        val bytes = ByteArray(length)
        it.readFully(bytes)
        require(it.read() == -1) { "El archivo de ajustes contiene datos adicionales." }
        decode(String(bytes, Charsets.US_ASCII))
    }

    fun write(encoded: String, output: OutputStream) {
        decode(encoded)
        val bytes = encoded.toByteArray(Charsets.US_ASCII)
        DataOutputStream(output).use {
            it.writeInt(Version.VERSION)
            it.writeInt(bytes.size)
            it.write(bytes)
        }
    }

    @Synchronized
    fun patch(original: File, output: File, encoded: String, seed: Long) {
        val settings = decode(encoded)
        val sink = object : OutputStream() { override fun write(b: Int) = Unit }
        PrintStream(sink).use { log ->
            val rom = Gen3RomHandler.Factory().create(Random(seed), log)
            require(rom.loadRom(original.absolutePath) && rom.getROMCode() == "BPES" && rom.isRomValid()) {
                "El randomizador necesita una ROM original de Esmeralda en español."
            }
            settings.tweakForRom(rom)
            settings.setCustomNames(FileFunctions.getCustomNames())
            val messages = ResourceBundle.getBundle("com.dabomstew.pkrandom.newgui.Bundle", Locale.ROOT)
            Randomizer(settings, rom, messages, false).randomize(output.absolutePath, log, seed)
            check(output.isFile && output.length() >= original.length()) { "No se pudo generar la ROM randomizada." }
        }
    }
}
