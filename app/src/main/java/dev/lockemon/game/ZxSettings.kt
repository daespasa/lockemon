package dev.lockemon.game

import com.dabomstew.pkrandom.FileFunctions
import com.dabomstew.pkrandom.Randomizer
import com.dabomstew.pkrandom.Settings
import com.dabomstew.pkrandom.Version
import com.dabomstew.pkrandom.romhandlers.*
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
    fun <T> withRom(file: File, seed: Long, log: PrintStream?, use: (RomHandler) -> T): T {
        val path = file.absolutePath
        val factory = when (file.extension) {
            "nds" -> listOf(Gen4RomHandler.Factory(), Gen5RomHandler.Factory()).firstOrNull { it.isLoadable(path) }
            "gb" -> Gen1RomHandler.Factory()
            "gbc" -> Gen2RomHandler.Factory()
            "gba" -> Gen3RomHandler.Factory()
            else -> null
        }
        val rom = requireNotNull(factory) { "ZX no reconoce la revisión del juego." }.create(Random(seed), log)
        try {
            require(rom.loadRom(path)) { "ZX no reconoce la revisión del juego." }
            return use(rom)
        } finally {
            if (rom is AbstractDSRomHandler) rom.dispose()
        }
    }

    fun patch(original: File, output: File, encoded: String, seed: Long, code: String = "BPES") {
        val settings = decode(encoded)
        val sink = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }
        PrintStream(sink).use { log ->
            withRom(original, seed, log) { rom ->
                val matches = when (code) {
                    "gb" -> rom is Gen1RomHandler
                    "gbc" -> rom is Gen2RomHandler
                    else -> rom.getROMCode() == code
                }
                require(matches && rom.isRomValid()) {
                    "El randomizador necesita una ROM original compatible con ZX ($code)."
                }
                if (code != "BPES") settings.setRomName(rom.getROMName())
                settings.tweakForRom(rom)
                settings.setCustomNames(FileFunctions.getCustomNames())
                val messages = ResourceBundle.getBundle("com.dabomstew.pkrandom.newgui.Bundle", Locale.ROOT)
                Randomizer(settings, rom, messages, false).randomize(output.absolutePath, log, seed)
                val size = output.length()
                check(if (rom is AbstractDSRomHandler) size in 0x4000L..(512L * 1024 * 1024)
                    else size >= original.length()) { "No se pudo generar la ROM randomizada." }
            }
        }
    }
}
