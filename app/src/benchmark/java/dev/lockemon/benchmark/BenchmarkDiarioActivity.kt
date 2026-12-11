package dev.lockemon.benchmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import dev.lockemon.data.*
import dev.lockemon.game.AssetGameData
import dev.lockemon.gen3.*
import dev.lockemon.nds.Gen5Game
import dev.lockemon.ui.diario.DiarioScreen
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.SectionTabs
import dev.lockemon.ui.partida.PartidaScreen
import dev.lockemon.ui.theme.LockemonTheme
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/** La actividad y sus datos se incluyen únicamente en los APK instalados por los módulos de medición. */
class BenchmarkDiarioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val nds = intent.getBooleanExtra("nds", false)
        setContent {
            val data by produceState<AssetGameData?>(null) {
                value = withContext(Dispatchers.IO) { AssetGameData(applicationContext, if (nds) Gen5Game.B2W2 else null) }
            }
            ReportDrawnWhen { data != null }
            val room = remember { demoRoom(nds) }
            var tab by rememberSaveable { mutableIntStateOf(0) }
            LockemonTheme {
                Surface {
                    Column(Modifier.fillMaxSize().systemBarsPadding()) {
                        val catalog = data
                        Box(Modifier.weight(1f)) {
                            if (catalog != null) {
                                if (tab == 0) DiarioScreen(room, catalog, onPlay = {})
                                else PartidaScreen(room, catalog)
                            }
                        }
                        SectionTabs(listOf(Section.DIARIO, Section.PARTIDA), Section.entries[tab], { tab = it.ordinal })
                    }
                }
            }
        }
    }
}

private data class PartyEntry(val species: Int, val nickname: String, val level: Int, val hp: Int)
private data class Trainer(val id: String, val name: String, val color: String, val badges: Int, val team: List<PartyEntry>)

// Nombres, miembros, especies, niveles y porcentajes de PS de prototipos/B-Diario.dc.html.
private val trainers = listOf(
    Trainer("dani", "Dani", "#D2503C", 4, listOf(
        PartyEntry(281, "Brasa", 31, 100),
        PartyEntry(393, "Nube", 28, 64),
        PartyEntry(307, "Seta", 30, 88),
        PartyEntry(305, "Flecha", 29, 41),
        PartyEntry(338, "Chispa", 30, 100),
        PartyEntry(296, "Charco", 27, 15),
    )),
    Trainer("lucia", "Lucía", "#2F78D0", 5, listOf(
        PartyEntry(284, "Marshtomp", 32, 90),
        PartyEntry(383, "Lairon", 30, 72),
        PartyEntry(358, "Swablu", 29, 100),
        PartyEntry(339, "Numel", 28, 55),
        PartyEntry(336, "Hariyama", 31, 80),
        PartyEntry(72, "Tentacool", 28, 100),
    )),
    Trainer("marcos", "Marcos", "#3E8A34", 3, listOf(
        PartyEntry(278, "Grovyle", 27, 60),
        PartyEntry(302, "Ninjask", 26, 35),
        PartyEntry(337, "Electrike", 25, 100),
        PartyEntry(313, "Wailmer", 26, 90),
        PartyEntry(75, "Graveler", 27, 18),
    )),
    Trainer("irene", "Irene", "#8A5A00", 4, listOf(
        PartyEntry(287, "Mightyena", 30, 100),
        PartyEntry(322, "Sableye", 29, 70),
        PartyEntry(357, "Medicham", 31, 95),
        PartyEntry(310, "Pelipper", 30, 100),
        PartyEntry(363, "Roselia", 28, 45),
        PartyEntry(341, "Spheal", 26, 100),
    )),
)

private fun demoRoom(nds: Boolean): RoomState {
    val room = if (nds) RoomDto(id = "unova", name = "Liga Teselia", game = "IREO", graveyardBox = 24)
        else RoomDto(id = "hoenn", name = "Liga Hoenn")
    val boxCount = if (nds) 24 else 14
    val zero = Stats(0, 0, 0, 0, 0, 0)
    val members = trainers.mapIndexed { index, trainer ->
        val party = trainer.team.mapIndexed { slot, mon ->
            Pokemon(
                pid = (index * 100 + slot + 1).toLong(), otId = index.toLong(), nickname = mon.nickname,
                otName = trainer.name, species = if (nds) 495 + index * 6 + slot else mon.species, heldItem = 0, experience = 0,
                friendship = 70, moves = List(4) { 0 }, pp = List(4) { 0 }, evs = zero, ivs = zero,
                isEgg = false, abilitySlot = 0, metLocation = 0, level = mon.level,
                currentHp = mon.hp, maxHp = 100, stats = null,
            )
        }
        val summary = SaveSummary(if (nds) null else GameVersion.EMERALD_ES, trainer.name, index, 0, 0, 0,
            trainer.badges, party.size, 0, 0, party, List(boxCount) { List(30) { null } },
            List(boxCount) { "Caja ${it + 1}" }, 0, emptyMap(), 1)
        MemberView(trainer.id, trainer.name, trainer.color, index == 0, trainer.badges, summary, emptyList())
    }
    val now = Instant.now()
    val events = buildList {
        for (member in members) {
            fun addEvent(kind: String, payload: JsonObject) {
                val id = size
                add(EventDto(id.toString(), room.id, member.memberId, kind, payload, now.minusSeconds(id * 600L).toString()))
            }
            addEvent("badge", buildJsonObject { put("badge", member.badges) })
            member.summary!!.party.forEach { mon ->
                addEvent("capture", buildJsonObject { put("species", mon.species); put("nickname", mon.nickname) })
            }
        }
    }
    return RoomState(room, members, events)
}
