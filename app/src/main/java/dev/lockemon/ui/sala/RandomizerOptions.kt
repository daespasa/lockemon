package dev.lockemon.ui.sala

import com.dabomstew.pkrandom.MiscTweak
import com.dabomstew.pkrandom.Settings
import com.dabomstew.pkrandom.pokemon.GenRestrictions
import com.dabomstew.pkrandom.pokemon.ExpCurve
import dev.lockemon.game.ZxSettings
import dev.lockemon.ui.ajustes.OptionRow

internal enum class RandomPreset(val title: String) {
    OFF("ORIGINAL"), ROUTES("RUTAS E INICIALES"), LEAGUE("ENTRENADORES Y LIGA"), CHAOS("CAOS"), CUSTOM("PERSONALIZADO");

    fun settings(): Settings = ZxSettings.blank().apply {
        if (this@RandomPreset in listOf(ROUTES, CHAOS)) {
            setStartersMod(false, false, false, true)
            setWildPokemonMod(false, false, true, false)
            setBlockWildLegendaries(true)
        }
        if (this@RandomPreset in listOf(LEAGUE, CHAOS)) {
            setTrainersMod(false, true, false, false, false, false)
            setTrainersUsePokemonOfSimilarStrength(true)
            setTrainersBlockLegendaries(true)
            setTrainersBlockEarlyWonderGuard(true)
            setRivalCarriesStarterThroughout(true)
        }
        if (this@RandomPreset == CHAOS) {
            setAbilitiesMod(false, true)
            setTypesMod(false, true, false)
            setFieldItemsMod(false, false, false, true)
            setTmsMod(false, true)
            setFullHMCompat(true)
        }
    }
}

internal val randomGroups = listOf(
    "INICIALES Y REGALOS",
    "ENCUENTROS",
    "ENTRENADORES",
    "POKÉMON Y EVOLUCIONES",
    "MOVIMIENTOS, MT Y TUTORES",
    "OBJETOS Y TIENDAS",
    "AJUSTES DEL JUEGO",
)

internal fun randomRows(group: Int, s: Settings, changed: (String) -> Unit): List<OptionRow> = buildList {
    fun toggle(name: String, value: Boolean, change: (Boolean) -> Unit) {
        add(OptionRow("zx-$name", name, if (value) "SÍ" else "NO", step = {
            change(!value)
            changed(s.toString())
        }) {})
    }

    fun number(name: String, value: Int, range: IntRange, delta: Int, change: (Int) -> Unit) {
        add(OptionRow("zx-$name", name, value.toString(), step = {
            change((value + it * delta).coerceIn(range))
            changed(s.toString())
        }) {})
    }

    fun modes(name: String, selected: Enum<*>, change: (BooleanArray) -> Unit, vararg titles: String) {
        val indexes = titles.indices.filter { titles[it] != "*" }
        add(OptionRow("zx-$name", name, titles[selected.ordinal].takeUnless { it == "*" } ?: "IMPORTADO", step = {
            val position = indexes.indexOf(selected.ordinal)
            val index = indexes[(position + it).mod(indexes.size)]
            change(BooleanArray(titles.size) { it == index })
            changed(s.toString())
        }) {})
    }

    when (group) {
        0 -> {
            modes("Iniciales", s.startersMod, { s.setStartersMod(*it) }, "Originales", "Personalizados", "Al azar", "Con dos evoluciones")
            if (s.startersMod == Settings.StartersMod.CUSTOM) s.customStarters.forEachIndexed { index, id ->
                number("Inicial ${index + 1} (Pokédex)", id, 1..386, 1) { next ->
                    s.customStarters = s.customStarters.copyOf().also { it[index] = next }
                }
            }
            toggle("Objetos de los iniciales", s.isRandomizeStartersHeldItems, s::setRandomizeStartersHeldItems)
            toggle("Excluir objetos malos de iniciales", s.isBanBadRandomStarterHeldItems, s::setBanBadRandomStarterHeldItems)
            modes("Encuentros fijos", s.staticPokemonMod, { s.setStaticPokemonMod(*it) }, "Originales", "Por clase", "Al azar", "Fuerza similar")
            toggle("Limitar legendarios fijos", s.isLimitMainGameLegendaries, s::setLimitMainGameLegendaries)
            toggle("Limitar especies de 600 puntos", s.isLimit600, s::setLimit600)
            toggle("Ajustar nivel de encuentros fijos", s.isStaticLevelModified, s::setStaticLevelModified)
            number("Nivel de fijos (%)", s.staticLevelModifier, -50..50, 5, s::setStaticLevelModifier)
            toggle("Ajustar música de encuentros fijos", s.isCorrectStaticMusic, s::setCorrectStaticMusic)
            modes("Intercambios con PNJ", s.inGameTradesMod, { s.setInGameTradesMod(*it) }, "Originales", "Cambiar el que recibes", "Cambiar ambos")
            toggle("Apodos de intercambio", s.isRandomizeInGameTradesNicknames, s::setRandomizeInGameTradesNicknames)
            toggle("Entrenador de origen", s.isRandomizeInGameTradesOTs, s::setRandomizeInGameTradesOTs)
            toggle("IV de intercambio", s.isRandomizeInGameTradesIVs, s::setRandomizeInGameTradesIVs)
            toggle("Objetos de intercambio", s.isRandomizeInGameTradesItems, s::setRandomizeInGameTradesItems)
        }
        1 -> {
            modes("Encuentros salvajes", s.wildPokemonMod, { s.setWildPokemonMod(*it) }, "Originales", "Al azar", "Por zona", "Por especie")
            modes("Criterio de encuentros", s.wildPokemonRestrictionMod, { s.setWildPokemonRestrictionMod(*it) }, "Ninguno", "Fuerza similar", "Completar Pokédex", "Temática de tipo")
            toggle("Excluir legendarios salvajes", s.isBlockWildLegendaries, s::setBlockWildLegendaries)
            toggle("Aplicar captura mínima", s.isUseMinimumCatchRate, s::setUseMinimumCatchRate)
            number("Captura mínima", s.minimumCatchRateLevel, 1..4, 1, s::setMinimumCatchRateLevel)
            toggle("Objetos de salvajes", s.isRandomizeWildPokemonHeldItems, s::setRandomizeWildPokemonHeldItems)
            toggle("Excluir objetos malos de salvajes", s.isBanBadRandomWildPokemonHeldItems, s::setBanBadRandomWildPokemonHeldItems)
            toggle("Ajustar nivel de salvajes", s.isWildLevelsModified, s::setWildLevelsModified)
            number("Nivel de salvajes (%)", s.wildLevelModifier, -50..50, 5, s::setWildLevelModifier)
        }
        2 -> {
            modes("Equipos", s.trainersMod, { s.setTrainersMod(*it) }, "Originales", "Al azar", "Distribuidos", "*", "Temáticos", "Líderes y Liga temáticos")
            toggle("El rival conserva su inicial", s.isRivalCarriesStarterThroughout, s::setRivalCarriesStarterThroughout)
            toggle("Mantener fuerza similar", s.isTrainersUsePokemonOfSimilarStrength, s::setTrainersUsePokemonOfSimilarStrength)
            toggle("Respetar distribución de tipos", s.isTrainersMatchTypingDistribution, s::setTrainersMatchTypingDistribution)
            toggle("Excluir legendarios", s.isTrainersBlockLegendaries, s::setTrainersBlockLegendaries)
            toggle("Evitar Superguarda al inicio", s.isTrainersBlockEarlyWonderGuard, s::setTrainersBlockEarlyWonderGuard)
            toggle("Nombres de entrenadores", s.isRandomizeTrainerNames, s::setRandomizeTrainerNames)
            toggle("Nombres de clases", s.isRandomizeTrainerClassNames, s::setRandomizeTrainerClassNames)
            toggle("Forzar evoluciones completas", s.isTrainersForceFullyEvolved, s::setTrainersForceFullyEvolved)
            number("Nivel de evolución completa", s.trainersForceFullyEvolvedLevel, 30..65, 1, s::setTrainersForceFullyEvolvedLevel)
            toggle("Ajustar niveles", s.isTrainersLevelModified, s::setTrainersLevelModified)
            number("Nivel de entrenadores (%)", s.trainersLevelModifier, -50..50, 5, s::setTrainersLevelModifier)
            number("Pokémon exclusivos del Alto Mando", s.eliteFourUniquePokemonNumber, 0..6, 1, s::setEliteFourUniquePokemonNumber)
            number("Pokémon extra de jefes", s.additionalBossTrainerPokemon, 0..5, 1, s::setAdditionalBossTrainerPokemon)
            number("Pokémon extra de rivales", s.additionalImportantTrainerPokemon, 0..5, 1, s::setAdditionalImportantTrainerPokemon)
            number("Pokémon extra de entrenadores", s.additionalRegularTrainerPokemon, 0..5, 1, s::setAdditionalRegularTrainerPokemon)
            toggle("Objetos de jefes", s.isRandomizeHeldItemsForBossTrainerPokemon, s::setRandomizeHeldItemsForBossTrainerPokemon)
            toggle("Objetos de rivales", s.isRandomizeHeldItemsForImportantTrainerPokemon, s::setRandomizeHeldItemsForImportantTrainerPokemon)
            toggle("Objetos de entrenadores", s.isRandomizeHeldItemsForRegularTrainerPokemon, s::setRandomizeHeldItemsForRegularTrainerPokemon)
            toggle("Solo objetos consumibles", s.isConsumableItemsOnlyForTrainers, s::setConsumableItemsOnlyForTrainers)
            toggle("Solo objetos adecuados", s.isSensibleItemsOnlyForTrainers, s::setSensibleItemsOnlyForTrainers)
            toggle("Objeto para el de mayor nivel", s.isHighestLevelGetsItemsForTrainers, s::setHighestLevelGetsItemsForTrainers)
            toggle("Combates dobles", s.isDoubleBattleMode, s::setDoubleBattleMode)
            toggle("Posibilidad de shiny en equipos", s.isShinyChance, s::setShinyChance)
            toggle("Mejorar movimientos de entrenadores", s.isBetterTrainerMovesets, s::setBetterTrainerMovesets)
        }
        3 -> {
            modes("Estadísticas", s.baseStatisticsMod, { s.setBaseStatisticsMod(*it) }, "Originales", "Reordenadas", "Al azar")
            toggle("Estadísticas coherentes al evolucionar", s.isBaseStatsFollowEvolutions, s::setBaseStatsFollowEvolutions)
            toggle("Variar estadísticas de evolución", s.isAssignEvoStatsRandomly, s::setAssignEvoStatsRandomly)
            toggle("Actualizar estadísticas", s.isUpdateBaseStats, s::setUpdateBaseStats)
            number("Generación de estadísticas", s.updateBaseStatsToGeneration, 6..8, 1, s::setUpdateBaseStatsToGeneration)
            modes("Tipos", s.typesMod, { s.setTypesMod(*it) }, "Originales", "Conservar al evolucionar", "Al azar")
            toggle("Forzar dos tipos", s.isDualTypeOnly, s::setDualTypeOnly)
            modes("Habilidades", s.abilitiesMod, { s.setAbilitiesMod(*it) }, "Originales", "Al azar")
            toggle("Permitir Superguarda", s.isAllowWonderGuard, s::setAllowWonderGuard)
            toggle("Habilidades coherentes al evolucionar", s.isAbilitiesFollowEvolutions, s::setAbilitiesFollowEvolutions)
            toggle("Excluir habilidades trampa", s.isBanTrappingAbilities, s::setBanTrappingAbilities)
            toggle("Excluir habilidades negativas", s.isBanNegativeAbilities, s::setBanNegativeAbilities)
            toggle("Excluir habilidades débiles", s.isBanBadAbilities, s::setBanBadAbilities)
            toggle("Agrupar habilidades equivalentes", s.isWeighDuplicateAbilitiesTogether, s::setWeighDuplicateAbilitiesTogether)
            toggle("Forzar dos habilidades", s.isEnsureTwoAbilities, s::setEnsureTwoAbilities)
            modes("Evoluciones", s.evolutionsMod, { s.setEvolutionsMod(*it) }, "Originales", "Al azar", "Al azar en cada nivel")
            toggle("Evoluciones de fuerza similar", s.isEvosSimilarStrength, s::setEvosSimilarStrength)
            toggle("Evoluciones del mismo tipo", s.isEvosSameTyping, s::setEvosSameTyping)
            toggle("Hasta tres etapas", s.isEvosMaxThreeStages, s::setEvosMaxThreeStages)
            toggle("Forzar evoluciones distintas", s.isEvosForceChange, s::setEvosForceChange)
            toggle("Hacer posibles los intercambios evolutivos", s.isChangeImpossibleEvolutions, s::setChangeImpossibleEvolutions)
            toggle("Facilitar evoluciones", s.isMakeEvolutionsEasier, s::setMakeEvolutionsEasier)
            toggle("Quitar evoluciones según la hora", s.isRemoveTimeBasedEvolutions, s::setRemoveTimeBasedEvolutions)
            toggle("Normalizar curvas de experiencia", s.isStandardizeEXPCurves, s::setStandardizeEXPCurves)
            modes("A quién cambia la experiencia", s.expCurveMod, { s.setExpCurveMod(*it) }, "Legendarios", "Legendarios fuertes", "Todos")
            val curves = listOf("Lenta", "Medio lenta", "Medio rápida", "Rápida", "Errática", "Fluctuante")
            modes("Curva de experiencia", s.selectedEXPCurve, { selected ->
                s.setSelectedEXPCurve(ExpCurve.values()[selected.indexOfFirst { it }])
            }, *curves.toTypedArray())

        }
        4 -> {
            toggle("Actualizar movimientos", s.isUpdateMoves, s::setUpdateMoves)
            number("Generación de movimientos", s.updateMovesToGeneration, 4..8, 1, s::setUpdateMovesToGeneration)
            toggle("Potencia de movimientos", s.isRandomizeMovePowers, s::setRandomizeMovePowers)
            toggle("Precisión de movimientos", s.isRandomizeMoveAccuracies, s::setRandomizeMoveAccuracies)
            toggle("PP de movimientos", s.isRandomizeMovePPs, s::setRandomizeMovePPs)
            toggle("Tipos de movimientos", s.isRandomizeMoveTypes, s::setRandomizeMoveTypes)
            modes("Aprendizaje", s.movesetsMod, { s.setMovesetsMod(*it) }, "Original", "Preferir mismo tipo", "Al azar", "Solo Metrónomo")
            toggle("Garantizar movimientos iniciales", s.isStartWithGuaranteedMoves, s::setStartWithGuaranteedMoves)
            number("Movimientos iniciales", s.guaranteedMoveCount, 2..4, 1, s::setGuaranteedMoveCount)
            toggle("Ordenar ataques por potencia", s.isReorderDamagingMoves, s::setReorderDamagingMoves)
            toggle("Garantizar ataques útiles", s.isMovesetsForceGoodDamaging, s::setMovesetsForceGoodDamaging)
            number("Ataques útiles (%)", s.movesetsGoodDamagingPercent, 0..100, 5, s::setMovesetsGoodDamagingPercent)
            toggle("Excluir ataques muy fuertes", s.isBlockBrokenMovesetMoves, s::setBlockBrokenMovesetMoves)
            toggle("Movimiento al evolucionar", s.isEvolutionMovesForAll, s::setEvolutionMovesForAll)
            modes("Contenido de MT", s.tmsMod, { s.setTmsMod(*it) }, "Original", "Al azar")
            modes("Compatibilidad MT y MO", s.tmsHmsCompatibilityMod, { s.setTmsHmsCompatibilityMod(*it) }, "Original", "Preferir tipo", "Al azar", "Total")
            toggle("Compatibilidad total con MO", s.isFullHMCompat, s::setFullHMCompat)
            toggle("Compatibilidad con ataques aprendidos", s.isTmLevelUpMoveSanity, s::setTmLevelUpMoveSanity)
            toggle("Conservar MT de campo", s.isKeepFieldMoveTMs, s::setKeepFieldMoveTMs)
            toggle("Garantizar MT de ataque útiles", s.isTmsForceGoodDamaging, s::setTmsForceGoodDamaging)
            number("MT útiles (%)", s.tmsGoodDamagingPercent, 0..100, 5, s::setTmsGoodDamagingPercent)
            toggle("Excluir MT muy fuertes", s.isBlockBrokenTMMoves, s::setBlockBrokenTMMoves)
            toggle("Compatibilidad coherente al evolucionar", s.isTmsFollowEvolutions, s::setTmsFollowEvolutions)
            modes("Movimientos de los tutores", s.moveTutorMovesMod, { s.setMoveTutorMovesMod(*it) }, "Originales", "Al azar")
            modes("Compatibilidad con tutores", s.moveTutorsCompatibilityMod, { s.setMoveTutorsCompatibilityMod(*it) }, "Original", "Preferir tipo", "Al azar", "Total")
            toggle("Tutores y ataques aprendidos", s.isTutorLevelUpMoveSanity, s::setTutorLevelUpMoveSanity)
            toggle("Conservar tutores de campo", s.isKeepFieldMoveTutors, s::setKeepFieldMoveTutors)
            toggle("Garantizar tutores de ataque útiles", s.isTutorsForceGoodDamaging, s::setTutorsForceGoodDamaging)
            number("Tutores útiles (%)", s.tutorsGoodDamagingPercent, 0..100, 5, s::setTutorsGoodDamagingPercent)
            toggle("Excluir tutores muy fuertes", s.isBlockBrokenTutorMoves, s::setBlockBrokenTutorMoves)
            toggle("Tutores coherentes al evolucionar", s.isTutorFollowEvolutions, s::setTutorFollowEvolutions)
        }
        5 -> {
            modes("Objetos del suelo", s.fieldItemsMod, { s.setFieldItemsMod(*it) }, "Originales", "Mezclados", "Al azar", "Al azar equilibrado")
            toggle("Excluir objetos malos del suelo", s.isBanBadRandomFieldItems, s::setBanBadRandomFieldItems)
            modes("Tiendas dentro del juego", s.shopItemsMod, { s.setShopItemsMod(*it) }, "Originales", "Mezcladas", "Al azar")
            toggle("Excluir objetos malos de tiendas", s.isBanBadRandomShopItems, s::setBanBadRandomShopItems)
            toggle("Excluir objetos habituales", s.isBanRegularShopItems, s::setBanRegularShopItems)
            toggle("Excluir objetos demasiado fuertes", s.isBanOPShopItems, s::setBanOPShopItems)
            toggle("Equilibrar precios de tiendas", s.isBalanceShopPrices, s::setBalanceShopPrices)
            toggle("Garantizar objetos de evolución", s.isGuaranteeEvolutionItems, s::setGuaranteeEvolutionItems)
            toggle("Garantizar objetos X", s.isGuaranteeXItems, s::setGuaranteeXItems)
            modes("Objetos de Recogida", s.pickupItemsMod, { s.setPickupItemsMod(*it) }, "Originales", "Al azar")
            toggle("Excluir objetos malos de Recogida", s.isBanBadRandomPickupItems, s::setBanBadRandomPickupItems)
        }
        else -> {
            toggle("Modo carrera de ZX", s.isRaceMode, s::setRaceMode)
            val restriction = s.currentRestrictions
            val allowed = restriction?.toInt() ?: 7
            listOf("Kanto", "Johto", "Hoenn").forEachIndexed { index, region ->
                val bit = 1 shl index
                toggle("Permitir $region", allowed and bit != 0) { enable ->
                    val next = if (enable) allowed or bit else allowed and bit.inv()
                    if (next != 0) {
                        s.isLimitPokemon = next and 7 != 7
                        s.currentRestrictions = GenRestrictions(next)
                    }
                }
            }
            toggle("Incluir parientes evolutivos", allowed and 128 != 0) { enable ->
                s.isLimitPokemon = true
                s.currentRestrictions = GenRestrictions(if (enable) allowed or 128 else allowed and 128.inv())
            }
            listOf(
                MiscTweak.FASTEST_TEXT to "Texto instantáneo",
                MiscTweak.RUNNING_SHOES_INDOORS to "Correr en interiores",
                MiscTweak.RANDOMIZE_PC_POTION to "Cambiar la poción del PC",
                MiscTweak.NATIONAL_DEX_AT_START to "Pokédex nacional al inicio",
                MiscTweak.UPDATE_TYPE_EFFECTIVENESS to "Actualizar tabla de tipos",
                MiscTweak.LOWER_CASE_POKEMON_NAMES to "Nombres en minúsculas",
                MiscTweak.RANDOMIZE_CATCHING_TUTORIAL to "Cambiar tutorial de captura",
                MiscTweak.BAN_LUCKY_EGG to "Excluir Huevo Suerte de premios",
                MiscTweak.RUN_WITHOUT_RUNNING_SHOES to "Correr desde el inicio",
            ).forEach { (setting, title) ->
                val mask = setting.value
                toggle(title, s.currentMiscTweaks and mask != 0) { enable ->
                    s.currentMiscTweaks = if (enable) s.currentMiscTweaks or mask else s.currentMiscTweaks and mask.inv()
                }
            }
        }
    }
}
