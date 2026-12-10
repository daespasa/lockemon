package dev.lockemon.ui.sala

import com.dabomstew.pkrandom.MiscTweak
import com.dabomstew.pkrandom.Settings
import com.dabomstew.pkrandom.pokemon.ExpCurve
import com.dabomstew.pkrandom.pokemon.GenRestrictions
import dev.lockemon.game.ZxSettings

internal enum class RandomPreset(
    val title: String,
    val subtitle: String,
    val icon: String,
    val badge: String?,
    val highlights: List<String>,
) {
    OFF(
        title = "Original",
        subtitle = "Esmeralda tal cual, sin randomizar.",
        icon = "town-map",
        badge = null,
        highlights = listOf("Sin cambios"),
    ),
    ROUTES(
        title = "Equilibrado",
        subtitle = "Randomlocke justo: fuerza similar, evoluciones posibles y mejoras QoL.",
        icon = "ultra-ball",
        badge = "RECOMENDADO",
        highlights = listOf("Iniciales 3 fases", "Fuerza similar", "Pokédex Nac.", "QoL"),
    ),
    LEAGUE(
        title = "Completo",
        subtitle = "Añade líderes temáticos, habilidades, movimientos, MTs y objetos del suelo.",
        icon = "vs-seeker",
        badge = "MÁS VARIEDAD",
        highlights = listOf("Líderes temáticos", "Habilidades", "Ataques y MT", "Objetos"),
    ),
    CHAOS(
        title = "Caos total",
        subtitle = "Tipos, habilidades, evoluciones y tiendas al azar con protecciones anti-softlock.",
        icon = "enigma-berry",
        badge = "IMPREDECIBLE",
        highlights = listOf("Tipos y habs.", "Evoluciones", "Tiendas", "Anti-softlock"),
    ),
    CUSTOM(
        title = "Personalizado",
        subtitle = "Ajustes modificados o importados desde .rnqs.",
        icon = "dowsing-machine",
        badge = null,
        highlights = emptyList(),
    );

    fun settings(): Settings = ZxSettings.blank().apply {
        val qolMask = MiscTweak.NATIONAL_DEX_AT_START.value or
            MiscTweak.FASTEST_TEXT.value or
            MiscTweak.RUNNING_SHOES_INDOORS.value or
            MiscTweak.RUN_WITHOUT_RUNNING_SHOES.value
        if (this@RandomPreset == OFF) return@apply

        // Base común de calidad de vida y protecciones en Esmeralda
        setUseMinimumCatchRate(true)
        setBlockWildLegendaries(true)
        setTrainersBlockLegendaries(true)
        setTrainersBlockEarlyWonderGuard(true)
        setRivalCarriesStarterThroughout(true)
        setBetterTrainerMovesets(true)
        setChangeImpossibleEvolutions(true)
        setRemoveTimeBasedEvolutions(true)
        currentMiscTweaks = qolMask

        when (this@RandomPreset) {
            ROUTES -> {
                setStartersMod(false, false, false, true) // 3 fases
                setWildPokemonMod(false, false, true, false) // Por zona
                setWildPokemonRestrictionMod(false, true, false, false) // Fuerza similar
                setMinimumCatchRateLevel(2)
                setTrainersMod(false, true, false, false, false, false) // Al azar
                setTrainersUsePokemonOfSimilarStrength(true)
                setTrainersForceFullyEvolved(true)
                setTrainersForceFullyEvolvedLevel(40)
            }
            LEAGUE -> {
                setStartersMod(false, false, false, true)
                setStaticPokemonMod(false, false, false, true) // Fuerza similar
                setLimitMainGameLegendaries(true)
                setWildPokemonMod(false, false, true, false)
                setWildPokemonRestrictionMod(false, true, false, false)
                setMinimumCatchRateLevel(2)
                setTrainersMod(false, false, false, false, false, true) // Líderes y Liga temáticos
                setTrainersUsePokemonOfSimilarStrength(true)
                setTrainersForceFullyEvolved(true)
                setTrainersForceFullyEvolvedLevel(40)
                setAdditionalBossTrainerPokemon(1)
                setAbilitiesMod(false, true)
                setAbilitiesFollowEvolutions(true)
                setAllowWonderGuard(false)
                setBanTrappingAbilities(true)
                setBanNegativeAbilities(true)
                setMovesetsMod(false, true, false, false) // Preferir mismo tipo
                setStartWithGuaranteedMoves(true)
                setGuaranteedMoveCount(2)
                setReorderDamagingMoves(true)
                setMovesetsForceGoodDamaging(true)
                setMovesetsGoodDamagingPercent(75)
                setBlockBrokenMovesetMoves(true)
                setTmsMod(false, true)
                setTmsHmsCompatibilityMod(false, true, false, false) // Preferir tipo
                setFullHMCompat(true)
                setKeepFieldMoveTMs(true)
                setFieldItemsMod(false, false, false, true) // Al azar equilibrado
                setBanBadRandomFieldItems(true)
            }
            CHAOS -> {
                setStartersMod(false, false, true, false) // Al azar total
                setStaticPokemonMod(false, false, true, false)
                setWildPokemonMod(false, true, false, false)
                setMinimumCatchRateLevel(3)
                setRandomizeWildPokemonHeldItems(true)
                setBanBadRandomWildPokemonHeldItems(true)
                setTrainersMod(false, true, false, false, false, false)
                setRandomizeHeldItemsForBossTrainerPokemon(true)
                setSensibleItemsOnlyForTrainers(true)
                setTypesMod(false, true, false) // Conservar al evolucionar
                setAbilitiesMod(false, true)
                setAllowWonderGuard(false)
                setBanTrappingAbilities(true)
                setBanNegativeAbilities(true)
                setEvolutionsMod(false, true, false) // Al azar
                setEvosSimilarStrength(true)
                setEvosMaxThreeStages(true)
                setMovesetsMod(false, true, false, false)
                setStartWithGuaranteedMoves(true)
                setGuaranteedMoveCount(2)
                setMovesetsForceGoodDamaging(true)
                setMovesetsGoodDamagingPercent(75)
                setBlockBrokenMovesetMoves(true)
                setTmsMod(false, true)
                setFullHMCompat(true)
                setMoveTutorMovesMod(false, true)
                setFieldItemsMod(false, false, false, true)
                setBanBadRandomFieldItems(true)
                setShopItemsMod(false, false, true) // Tiendas al azar
                setBanBadRandomShopItems(true)
                setBanOPShopItems(true)
                setBalanceShopPrices(true)
            }
            OFF, CUSTOM -> Unit
        }
    }
}

internal sealed interface RandomControl {
    val id: String
    val label: String

    data class Toggle(
        override val id: String,
        override val label: String,
        val subtitle: String? = null,
        val checked: Boolean,
        val onToggle: (Boolean) -> Unit,
    ) : RandomControl

    data class Chips(
        override val id: String,
        override val label: String,
        val options: List<Pair<Int, String>>,
        val selectedIndex: Int,
        val onSelect: (Int) -> Unit,
    ) : RandomControl

    data class Stepper(
        override val id: String,
        override val label: String,
        val subtitle: String? = null,
        val value: Int,
        val range: IntRange,
        val stepSize: Int = 1,
        val unit: String = "",
        val onStep: (Int) -> Unit,
    ) : RandomControl
}

internal data class RandomGroup(
    val id: Int,
    val title: String,
    val icon: String,
    val activeCount: Int,
    val controls: List<RandomControl>,
)

/** Controles rápidos de calidad de vida para Esmeralda. */
internal fun qolControls(s: Settings, changed: (String) -> Unit): List<RandomControl.Toggle> {
    fun tweak(id: String, label: String, subtitle: String, mask: Int) = RandomControl.Toggle(
        id = id,
        label = label,
        subtitle = subtitle,
        checked = (s.currentMiscTweaks and mask) == mask,
    ) { enable ->
        s.currentMiscTweaks = if (enable) s.currentMiscTweaks or mask else s.currentMiscTweaks and mask.inv()
        changed(s.toString())
    }

    val runMask = MiscTweak.RUNNING_SHOES_INDOORS.value or MiscTweak.RUN_WITHOUT_RUNNING_SHOES.value
    return listOf(
        tweak(
            "qol-dex",
            "Pokédex Nacional al inicio",
            "Permite evolucionar especies de Kanto y Johto sin esperar a la Liga.",
            MiscTweak.NATIONAL_DEX_AT_START.value,
        ),
        RandomControl.Toggle(
            id = "qol-evos",
            label = "Hacer posibles evoluciones imposibles",
            subtitle = "Sustituye los intercambios evolutivos por subida de nivel o piedra.",
            checked = s.isChangeImpossibleEvolutions,
        ) {
            s.setChangeImpossibleEvolutions(it)
            changed(s.toString())
        },
        tweak(
            "qol-text",
            "Texto instantáneo",
            "Elimina la pausa letra a letra en los diálogos de Esmeralda.",
            MiscTweak.FASTEST_TEXT.value,
        ),
        tweak(
            "qol-run",
            "Correr desde el inicio y en interiores",
            "Permite correr con B desde Villa Raíz y dentro de edificios.",
            runMask,
        ),
    )
}

/** Construye las 7 secciones declarativas mostrando sub-opciones solo si la opción padre está activa. */
internal fun buildRandomGroups(s: Settings, changed: (String) -> Unit): List<RandomGroup> {
    fun toggle(id: String, label: String, value: Boolean, subtitle: String? = null, set: (Boolean) -> Unit) =
        RandomControl.Toggle(id = id, label = label, subtitle = subtitle, checked = value) {
            set(it)
            changed(s.toString())
        }

    fun stepper(
        id: String,
        label: String,
        value: Int,
        range: IntRange,
        stepSize: Int = 1,
        unit: String = "",
        subtitle: String? = null,
        set: (Int) -> Unit,
    ) = RandomControl.Stepper(
        id = id,
        label = label,
        subtitle = subtitle,
        value = value.coerceIn(range),
        range = range,
        stepSize = stepSize,
        unit = unit,
    ) { delta ->
        set((value + delta * stepSize).coerceIn(range))
        changed(s.toString())
    }

    fun chips(
        id: String,
        label: String,
        selected: Enum<*>,
        vararg items: Pair<Int, String>,
        set: (BooleanArray) -> Unit,
    ) = RandomControl.Chips(
        id = id,
        label = label,
        options = items.toList(),
        selectedIndex = selected.ordinal,
    ) { chosenOrdinal ->
        val maxOrdinal = maxOf(items.maxOf { it.first }, chosenOrdinal)
        set(BooleanArray(maxOrdinal + 1) { it == chosenOrdinal })
        changed(s.toString())
    }

    // Grupo 0: Iniciales, fijos y regalos
    val g0 = buildList {
        add(chips(
            "starters-mod", "Iniciales", s.startersMod,
            0 to "Originales", 1 to "Elegidos", 2 to "Al azar", 3 to "3 fases",
        ) { s.setStartersMod(*it) })
        if (s.startersMod == Settings.StartersMod.CUSTOM) {
            s.customStarters.forEachIndexed { idx, id ->
                add(stepper("starter-$idx", "Inicial ${idx + 1} (Pokédex)", id, 1..386) { next ->
                    s.customStarters = s.customStarters.copyOf().also { it[idx] = next }
                })
            }
        }
        if (s.startersMod != Settings.StartersMod.UNCHANGED) {
            add(toggle("starters-items", "Objetos equipados en iniciales", s.isRandomizeStartersHeldItems) {
                s.setRandomizeStartersHeldItems(it)
            })
            if (s.isRandomizeStartersHeldItems) {
                add(toggle("starters-ban-bad", "Excluir objetos perjudiciales", s.isBanBadRandomStarterHeldItems) {
                    s.setBanBadRandomStarterHeldItems(it)
                })
            }
        }
        add(chips(
            "static-mod", "Encuentros fijos", s.staticPokemonMod,
            0 to "Originales", 1 to "Por clase", 2 to "Al azar", 3 to "Fuerza similar",
        ) { s.setStaticPokemonMod(*it) })
        if (s.staticPokemonMod != Settings.StaticPokemonMod.UNCHANGED) {
            add(toggle("static-limit-leg", "Limitar legendarios principales", s.isLimitMainGameLegendaries) {
                s.setLimitMainGameLegendaries(it)
            })
            add(toggle("static-limit-600", "Limitar especies de 600 pts", s.isLimit600) { s.setLimit600(it) })
            add(toggle("static-music", "Ajustar música al legendario", s.isCorrectStaticMusic) {
                s.setCorrectStaticMusic(it)
            })
        }
        add(toggle("static-level-mod", "Modificar nivel de fijos", s.isStaticLevelModified) {
            s.setStaticLevelModified(it)
        })
        if (s.isStaticLevelModified) {
            add(stepper("static-level-pct", "Ajuste de nivel", s.staticLevelModifier, -50..50, 5, "%") {
                s.setStaticLevelModifier(it)
            })
        }
        add(chips(
            "trades-mod", "Intercambios con PNJ", s.inGameTradesMod,
            0 to "Originales", 1 to "El recibido", 2 to "Ambos",
        ) { s.setInGameTradesMod(*it) })
        if (s.inGameTradesMod != Settings.InGameTradesMod.UNCHANGED) {
            add(toggle("trades-nick", "Aleatorizar apodos", s.isRandomizeInGameTradesNicknames) {
                s.setRandomizeInGameTradesNicknames(it)
            })
            add(toggle("trades-ot", "Aleatorizar EO", s.isRandomizeInGameTradesOTs) {
                s.setRandomizeInGameTradesOTs(it)
            })
            add(toggle("trades-iv", "Aleatorizar IVs", s.isRandomizeInGameTradesIVs) {
                s.setRandomizeInGameTradesIVs(it)
            })
            add(toggle("trades-item", "Aleatorizar objeto", s.isRandomizeInGameTradesItems) {
                s.setRandomizeInGameTradesItems(it)
            })
        }
    }
    val g0Active = listOf(
        s.startersMod != Settings.StartersMod.UNCHANGED,
        s.staticPokemonMod != Settings.StaticPokemonMod.UNCHANGED,
        s.isStaticLevelModified,
        s.inGameTradesMod != Settings.InGameTradesMod.UNCHANGED,
    ).count { it }

    // Grupo 1: Encuentros salvajes
    val g1 = buildList {
        add(chips(
            "wild-mod", "Encuentros salvajes", s.wildPokemonMod,
            0 to "Originales", 1 to "Al azar", 2 to "Por zona", 3 to "Por especie",
        ) { s.setWildPokemonMod(*it) })
        if (s.wildPokemonMod != Settings.WildPokemonMod.UNCHANGED) {
            add(chips(
                "wild-restrict", "Criterio de reemplazo", s.wildPokemonRestrictionMod,
                0 to "Ninguno", 1 to "Fuerza similar", 2 to "Completar Pokédex", 3 to "Temática de tipo",
            ) { s.setWildPokemonRestrictionMod(*it) })
            add(toggle("wild-no-leg", "Excluir legendarios salvajes", s.isBlockWildLegendaries) {
                s.setBlockWildLegendaries(it)
            })
        }
        add(toggle("wild-items", "Objetos equipados en salvajes", s.isRandomizeWildPokemonHeldItems) {
            s.setRandomizeWildPokemonHeldItems(it)
        })
        if (s.isRandomizeWildPokemonHeldItems) {
            add(toggle("wild-ban-items", "Excluir objetos malos", s.isBanBadRandomWildPokemonHeldItems) {
                s.setBanBadRandomWildPokemonHeldItems(it)
            })
        }
        add(toggle("wild-level-mod", "Modificar nivel salvaje", s.isWildLevelsModified) {
            s.setWildLevelsModified(it)
        })
        if (s.isWildLevelsModified) {
            add(stepper("wild-level-pct", "Nivel salvaje", s.wildLevelModifier, -50..50, 5, "%") {
                s.setWildLevelModifier(it)
            })
        }
        add(toggle(
            "wild-catch-rate",
            "Garantizar ratio mínimo de captura",
            s.isUseMinimumCatchRate,
            "Facilita capturar Pokémon difíciles al inicio en Randomlocke.",
        ) { s.setUseMinimumCatchRate(it) })
        if (s.isUseMinimumCatchRate) {
            add(stepper("wild-catch-lvl", "Nivel de captura mínima", s.minimumCatchRateLevel, 1..4) {
                s.setMinimumCatchRateLevel(it)
            })
        }
    }
    val g1Active = listOf(
        s.wildPokemonMod != Settings.WildPokemonMod.UNCHANGED,
        s.isRandomizeWildPokemonHeldItems,
        s.isWildLevelsModified,
        s.isUseMinimumCatchRate,
    ).count { it }

    // Grupo 2: Entrenadores
    val g2 = buildList {
        add(chips(
            "trainers-mod", "Equipos rivales", s.trainersMod,
            0 to "Originales", 1 to "Al azar", 2 to "Distribuidos", 4 to "Temáticos", 5 to "Líderes/Liga",
        ) { s.setTrainersMod(*it) })
        if (s.trainersMod != Settings.TrainersMod.UNCHANGED || s.startersMod != Settings.StartersMod.UNCHANGED) {
            add(toggle("tr-rival", "El rival conserva su inicial", s.isRivalCarriesStarterThroughout) {
                s.setRivalCarriesStarterThroughout(it)
            })
        }
        if (s.trainersMod != Settings.TrainersMod.UNCHANGED) {
            add(toggle("tr-strength", "Mantener fuerza similar", s.isTrainersUsePokemonOfSimilarStrength) {
                s.setTrainersUsePokemonOfSimilarStrength(it)
            })
            add(toggle("tr-types", "Respetar distribución de tipos", s.isTrainersMatchTypingDistribution) {
                s.setTrainersMatchTypingDistribution(it)
            })
            add(toggle("tr-no-leg", "Excluir legendarios", s.isTrainersBlockLegendaries) {
                s.setTrainersBlockLegendaries(it)
            })
            add(toggle("tr-no-wg", "Evitar Superguarda al inicio", s.isTrainersBlockEarlyWonderGuard) {
                s.setTrainersBlockEarlyWonderGuard(it)
            })
            add(stepper("tr-e4-unique", "Pokémon únicos del Alto Mando", s.eliteFourUniquePokemonNumber, 0..6) {
                s.setEliteFourUniquePokemonNumber(it)
            })
            add(stepper("tr-add-boss", "Extra en jefes / líderes", s.additionalBossTrainerPokemon, 0..5) {
                s.setAdditionalBossTrainerPokemon(it)
            })
            add(stepper("tr-add-imp", "Extra en rivales", s.additionalImportantTrainerPokemon, 0..5) {
                s.setAdditionalImportantTrainerPokemon(it)
            })
            add(stepper("tr-add-reg", "Extra en entrenadores", s.additionalRegularTrainerPokemon, 0..5) {
                s.setAdditionalRegularTrainerPokemon(it)
            })
        }
        add(toggle("tr-better-moves", "Mejorar movimientos rivales", s.isBetterTrainerMovesets) {
            s.setBetterTrainerMovesets(it)
        })
        add(toggle("tr-evolved", "Forzar evoluciones completas", s.isTrainersForceFullyEvolved) {
            s.setTrainersForceFullyEvolved(it)
        })
        if (s.isTrainersForceFullyEvolved) {
            add(stepper("tr-evolved-lvl", "Nivel mínimo de evolución", s.trainersForceFullyEvolvedLevel, 30..65) {
                s.setTrainersForceFullyEvolvedLevel(it)
            })
        }
        add(toggle("tr-items-boss", "Objetos en equipos de jefes", s.isRandomizeHeldItemsForBossTrainerPokemon) {
            s.setRandomizeHeldItemsForBossTrainerPokemon(it)
        })
        add(toggle("tr-items-imp", "Objetos en equipos de rivales", s.isRandomizeHeldItemsForImportantTrainerPokemon) {
            s.setRandomizeHeldItemsForImportantTrainerPokemon(it)
        })
        add(toggle("tr-items-reg", "Objetos en entrenadores", s.isRandomizeHeldItemsForRegularTrainerPokemon) {
            s.setRandomizeHeldItemsForRegularTrainerPokemon(it)
        })
        if (s.isRandomizeHeldItemsForBossTrainerPokemon ||
            s.isRandomizeHeldItemsForImportantTrainerPokemon ||
            s.isRandomizeHeldItemsForRegularTrainerPokemon
        ) {
            add(toggle("tr-consumable", "Solo objetos consumibles", s.isConsumableItemsOnlyForTrainers) {
                s.setConsumableItemsOnlyForTrainers(it)
            })
            add(toggle("tr-sensible", "Solo objetos adecuados", s.isSensibleItemsOnlyForTrainers) {
                s.setSensibleItemsOnlyForTrainers(it)
            })
            add(toggle("tr-highest", "Objeto solo al de mayor nivel", s.isHighestLevelGetsItemsForTrainers) {
                s.setHighestLevelGetsItemsForTrainers(it)
            })
        }
        add(toggle("tr-names", "Aleatorizar nombres", s.isRandomizeTrainerNames) {
            s.setRandomizeTrainerNames(it)
        })
        add(toggle("tr-classes", "Aleatorizar clases", s.isRandomizeTrainerClassNames) {
            s.setRandomizeTrainerClassNames(it)
        })
        add(toggle("tr-level-mod", "Modificar niveles de entrenadores", s.isTrainersLevelModified) {
            s.setTrainersLevelModified(it)
        })
        if (s.isTrainersLevelModified) {
            add(stepper("tr-level-pct", "Ajuste de nivel", s.trainersLevelModifier, -50..50, 5, "%") {
                s.setTrainersLevelModifier(it)
            })
        }
        add(toggle("tr-double", "Todos los combates dobles", s.isDoubleBattleMode) { s.setDoubleBattleMode(it) })
        add(toggle("tr-shiny", "Posibilidad de shiny en equipos", s.isShinyChance) { s.setShinyChance(it) })
    }
    val g2Active = listOf(
        s.trainersMod != Settings.TrainersMod.UNCHANGED,
        s.isBetterTrainerMovesets,
        s.isTrainersForceFullyEvolved,
        s.isRandomizeHeldItemsForBossTrainerPokemon || s.isRandomizeHeldItemsForImportantTrainerPokemon || s.isRandomizeHeldItemsForRegularTrainerPokemon,
        s.isTrainersLevelModified,
        s.isDoubleBattleMode,
        s.isShinyChance,
    ).count { it }

    // Grupo 3: Pokémon, tipos, habilidades y evoluciones
    val g3 = buildList {
        add(chips(
            "stats-mod", "Estadísticas base", s.baseStatisticsMod,
            0 to "Originales", 1 to "Reordenadas", 2 to "Al azar",
        ) { s.setBaseStatisticsMod(*it) })
        if (s.baseStatisticsMod != Settings.BaseStatisticsMod.UNCHANGED) {
            add(toggle("stats-follow-evo", "Coherentes al evolucionar", s.isBaseStatsFollowEvolutions) {
                s.setBaseStatsFollowEvolutions(it)
            })
            add(toggle("stats-assign-rand", "Variar al evolucionar", s.isAssignEvoStatsRandomly) {
                s.setAssignEvoStatsRandomly(it)
            })
        }
        add(toggle("stats-update", "Actualizar estadísticas base", s.isUpdateBaseStats) {
            s.setUpdateBaseStats(it)
        })
        if (s.isUpdateBaseStats) {
            add(stepper("stats-gen", "Hasta generación", s.updateBaseStatsToGeneration, 6..8) {
                s.setUpdateBaseStatsToGeneration(it)
            })
        }
        add(chips(
            "types-mod", "Tipos de Pokémon", s.typesMod,
            0 to "Originales", 1 to "Según evolución", 2 to "Al azar",
        ) { s.setTypesMod(*it) })
        if (s.typesMod != Settings.TypesMod.UNCHANGED) {
            add(toggle("types-dual", "Forzar dos tipos", s.isDualTypeOnly) { s.setDualTypeOnly(it) })
        }
        add(chips(
            "abilities-mod", "Habilidades", s.abilitiesMod,
            0 to "Originales", 1 to "Al azar",
        ) { s.setAbilitiesMod(*it) })
        if (s.abilitiesMod != Settings.AbilitiesMod.UNCHANGED) {
            add(toggle("ab-follow-evo", "Coherentes al evolucionar", s.isAbilitiesFollowEvolutions) {
                s.setAbilitiesFollowEvolutions(it)
            })
            add(toggle("ab-wonderguard", "Permitir Superguarda", s.isAllowWonderGuard) { s.setAllowWonderGuard(it) })
            add(toggle("ab-ban-trap", "Excluir habilidades trampa", s.isBanTrappingAbilities) {
                s.setBanTrappingAbilities(it)
            })
            add(toggle("ab-ban-neg", "Excluir habilidades negativas", s.isBanNegativeAbilities) {
                s.setBanNegativeAbilities(it)
            })
            add(toggle("ab-ban-bad", "Excluir habilidades débiles", s.isBanBadAbilities) { s.setBanBadAbilities(it) })
            add(toggle("ab-weigh", "Agrupar equivalentes", s.isWeighDuplicateAbilitiesTogether) {
                s.setWeighDuplicateAbilitiesTogether(it)
            })
            add(toggle("ab-two", "Forzar dos habilidades", s.isEnsureTwoAbilities) { s.setEnsureTwoAbilities(it) })
        }
        add(chips(
            "evos-mod", "Evoluciones", s.evolutionsMod,
            0 to "Originales", 1 to "Al azar", 2 to "Cada nivel",
        ) { s.setEvolutionsMod(*it) })
        if (s.evolutionsMod != Settings.EvolutionsMod.UNCHANGED) {
            add(toggle("evos-strength", "Fuerza similar", s.isEvosSimilarStrength) { s.setEvosSimilarStrength(it) })
            add(toggle("evos-type", "Mismo tipo", s.isEvosSameTyping) { s.setEvosSameTyping(it) })
            add(toggle("evos-three", "Máximo 3 etapas", s.isEvosMaxThreeStages) { s.setEvosMaxThreeStages(it) })
            add(toggle("evos-change", "Forzar especie distinta", s.isEvosForceChange) { s.setEvosForceChange(it) })
        }
        add(toggle("evos-imp", "Posibilitar intercambios", s.isChangeImpossibleEvolutions) {
            s.setChangeImpossibleEvolutions(it)
        })
        add(toggle("evos-easy", "Facilitar evoluciones", s.isMakeEvolutionsEasier) { s.setMakeEvolutionsEasier(it) })
        add(toggle("evos-time", "Quitar evoluciones por hora", s.isRemoveTimeBasedEvolutions) {
            s.setRemoveTimeBasedEvolutions(it)
        })
        add(toggle("exp-std", "Normalizar curvas de EXP", s.isStandardizeEXPCurves) { s.setStandardizeEXPCurves(it) })
        if (s.isStandardizeEXPCurves) {
            add(chips("exp-target", "Aplicar a", s.expCurveMod, 0 to "Legendarios", 1 to "Fuertes", 2 to "Todos") {
                s.setExpCurveMod(*it)
            })
            add(chips(
                "exp-curve", "Curva", s.selectedEXPCurve,
                0 to "Lenta", 1 to "Med. lenta", 2 to "Med. rápida", 3 to "Rápida", 4 to "Errática", 5 to "Fluctuante",
            ) { selected ->
                val idx = selected.indexOfFirst { it }.coerceIn(ExpCurve.values().indices)
                s.setSelectedEXPCurve(ExpCurve.values()[idx])
            })
        }
    }
    val g3Active = listOf(
        s.baseStatisticsMod != Settings.BaseStatisticsMod.UNCHANGED,
        s.isUpdateBaseStats,
        s.typesMod != Settings.TypesMod.UNCHANGED,
        s.abilitiesMod != Settings.AbilitiesMod.UNCHANGED,
        s.evolutionsMod != Settings.EvolutionsMod.UNCHANGED,
        s.isChangeImpossibleEvolutions,
    ).count { it }

    // Grupo 4: Movimientos, MT y tutores
    val g4 = buildList {
        add(toggle("moves-update", "Actualizar datos de movimientos", s.isUpdateMoves) { s.setUpdateMoves(it) })
        if (s.isUpdateMoves) {
            add(stepper("moves-gen", "Hasta generación", s.updateMovesToGeneration, 4..8) {
                s.setUpdateMovesToGeneration(it)
            })
        }
        add(toggle("moves-power", "Potencia aleatoria", s.isRandomizeMovePowers) { s.setRandomizeMovePowers(it) })
        add(toggle("moves-acc", "Precisión aleatoria", s.isRandomizeMoveAccuracies) { s.setRandomizeMoveAccuracies(it) })
        add(toggle("moves-pp", "PP aleatorios", s.isRandomizeMovePPs) { s.setRandomizeMovePPs(it) })
        add(toggle("moves-types", "Tipos de ataques aleatorios", s.isRandomizeMoveTypes) {
            s.setRandomizeMoveTypes(it)
        })
        add(chips(
            "moveset-mod", "Aprendizaje por nivel", s.movesetsMod,
            0 to "Original", 1 to "Mismo tipo", 2 to "Al azar", 3 to "Metrónomo",
        ) { s.setMovesetsMod(*it) })
        if (s.movesetsMod != Settings.MovesetsMod.UNCHANGED) {
            add(toggle("ms-start-moves", "Garantizar ataques iniciales", s.isStartWithGuaranteedMoves) {
                s.setStartWithGuaranteedMoves(it)
            })
            if (s.isStartWithGuaranteedMoves) {
                add(stepper("ms-start-count", "Ataques iniciales", s.guaranteedMoveCount, 2..4) {
                    s.setGuaranteedMoveCount(it)
                })
            }
            add(toggle("ms-reorder", "Ordenar ataques por potencia", s.isReorderDamagingMoves) {
                s.setReorderDamagingMoves(it)
            })
            add(toggle("ms-good", "Garantizar ataques útiles", s.isMovesetsForceGoodDamaging) {
                s.setMovesetsForceGoodDamaging(it)
            })
            if (s.isMovesetsForceGoodDamaging) {
                add(stepper("ms-good-pct", "Ataques útiles", s.movesetsGoodDamagingPercent, 0..100, 5, "%") {
                    s.setMovesetsGoodDamagingPercent(it)
                })
            }
            add(toggle("ms-no-broken", "Excluir ataques muy fuertes", s.isBlockBrokenMovesetMoves) {
                s.setBlockBrokenMovesetMoves(it)
            })
            add(toggle("ms-evo-move", "Movimiento al evolucionar", s.isEvolutionMovesForAll) {
                s.setEvolutionMovesForAll(it)
            })
        }
        add(chips("tms-mod", "Contenido de MTs", s.tmsMod, 0 to "Original", 1 to "Al azar") { s.setTmsMod(*it) })
        if (s.tmsMod != Settings.TMsMod.UNCHANGED) {
            add(toggle("tms-keep-field", "Conservar MTs de campo", s.isKeepFieldMoveTMs) { s.setKeepFieldMoveTMs(it) })
            add(toggle("tms-good", "Garantizar MTs útiles", s.isTmsForceGoodDamaging) { s.setTmsForceGoodDamaging(it) })
            if (s.isTmsForceGoodDamaging) {
                add(stepper("tms-good-pct", "MTs útiles", s.tmsGoodDamagingPercent, 0..100, 5, "%") {
                    s.setTmsGoodDamagingPercent(it)
                })
            }
            add(toggle("tms-no-broken", "Excluir MTs muy fuertes", s.isBlockBrokenTMMoves) {
                s.setBlockBrokenTMMoves(it)
            })
        }
        add(chips(
            "tms-compat", "Compatibilidad MT/MO", s.tmsHmsCompatibilityMod,
            0 to "Original", 1 to "Mismo tipo", 2 to "Al azar", 3 to "Total",
        ) { s.setTmsHmsCompatibilityMod(*it) })
        if (s.tmsHmsCompatibilityMod != Settings.TMsHMsCompatibilityMod.UNCHANGED) {
            add(toggle("tms-sanity", "Respetar ataques aprendidos", s.isTmLevelUpMoveSanity) {
                s.setTmLevelUpMoveSanity(it)
            })
            add(toggle("tms-follow", "Coherente al evolucionar", s.isTmsFollowEvolutions) {
                s.setTmsFollowEvolutions(it)
            })
        }
        add(toggle("hms-full", "Compatibilidad total con MOs", s.isFullHMCompat) { s.setFullHMCompat(it) })
        add(chips(
            "tutor-mod", "Movimientos de tutores", s.moveTutorMovesMod,
            0 to "Originales", 1 to "Al azar",
        ) { s.setMoveTutorMovesMod(*it) })
        if (s.moveTutorMovesMod != Settings.MoveTutorMovesMod.UNCHANGED) {
            add(toggle("tutor-field", "Conservar tutores de campo", s.isKeepFieldMoveTutors) {
                s.setKeepFieldMoveTutors(it)
            })
            add(toggle("tutor-good", "Garantizar tutores útiles", s.isTutorsForceGoodDamaging) {
                s.setTutorsForceGoodDamaging(it)
            })
            if (s.isTutorsForceGoodDamaging) {
                add(stepper("tutor-good-pct", "Tutores útiles", s.tutorsGoodDamagingPercent, 0..100, 5, "%") {
                    s.setTutorsGoodDamagingPercent(it)
                })
            }
            add(toggle("tutor-broken", "Excluir tutores muy fuertes", s.isBlockBrokenTutorMoves) {
                s.setBlockBrokenTutorMoves(it)
            })
        }
        add(chips(
            "tutor-compat", "Compatibilidad con tutores", s.moveTutorsCompatibilityMod,
            0 to "Original", 1 to "Mismo tipo", 2 to "Al azar", 3 to "Total",
        ) { s.setMoveTutorsCompatibilityMod(*it) })
        if (s.moveTutorsCompatibilityMod != Settings.MoveTutorsCompatibilityMod.UNCHANGED) {
            add(toggle("tutor-sanity", "Respetar ataques aprendidos", s.isTutorLevelUpMoveSanity) {
                s.setTutorLevelUpMoveSanity(it)
            })
            add(toggle("tutor-follow", "Coherente al evolucionar", s.isTutorFollowEvolutions) {
                s.setTutorFollowEvolutions(it)
            })
        }
    }
    val g4Active = listOf(
        s.isUpdateMoves,
        s.movesetsMod != Settings.MovesetsMod.UNCHANGED,
        s.tmsMod != Settings.TMsMod.UNCHANGED,
        s.tmsHmsCompatibilityMod != Settings.TMsHMsCompatibilityMod.UNCHANGED,
        s.isFullHMCompat,
        s.moveTutorMovesMod != Settings.MoveTutorMovesMod.UNCHANGED,
    ).count { it }

    // Grupo 5: Objetos del juego y tiendas
    val g5 = buildList {
        add(chips(
            "field-items", "Objetos del suelo", s.fieldItemsMod,
            0 to "Originales", 1 to "Mezclados", 2 to "Al azar", 3 to "Equilibrados",
        ) { s.setFieldItemsMod(*it) })
        if (s.fieldItemsMod != Settings.FieldItemsMod.UNCHANGED) {
            add(toggle("field-ban-bad", "Excluir objetos malos del suelo", s.isBanBadRandomFieldItems) {
                s.setBanBadRandomFieldItems(it)
            })
        }
        add(chips(
            "shop-items", "Tiendas del juego", s.shopItemsMod,
            0 to "Originales", 1 to "Mezcladas", 2 to "Al azar",
        ) { s.setShopItemsMod(*it) })
        if (s.shopItemsMod != Settings.ShopItemsMod.UNCHANGED) {
            add(toggle("shop-ban-bad", "Excluir objetos malos", s.isBanBadRandomShopItems) {
                s.setBanBadRandomShopItems(it)
            })
            add(toggle("shop-ban-reg", "Excluir objetos habituales", s.isBanRegularShopItems) {
                s.setBanRegularShopItems(it)
            })
            add(toggle("shop-ban-op", "Excluir objetos muy fuertes", s.isBanOPShopItems) {
                s.setBanOPShopItems(it)
            })
            add(toggle("shop-prices", "Equilibrar precios", s.isBalanceShopPrices) { s.setBalanceShopPrices(it) })
            add(toggle("shop-evo", "Garantizar piedras/evolución", s.isGuaranteeEvolutionItems) {
                s.setGuaranteeEvolutionItems(it)
            })
            add(toggle("shop-x", "Garantizar objetos X", s.isGuaranteeXItems) { s.setGuaranteeXItems(it) })
        }
        add(chips("pickup-items", "Habilidad Recogida", s.pickupItemsMod, 0 to "Original", 1 to "Al azar") {
            s.setPickupItemsMod(*it)
        })
        if (s.pickupItemsMod != Settings.PickupItemsMod.UNCHANGED) {
            add(toggle("pickup-ban", "Excluir objetos malos", s.isBanBadRandomPickupItems) {
                s.setBanBadRandomPickupItems(it)
            })
        }
    }
    val g5Active = listOf(
        s.fieldItemsMod != Settings.FieldItemsMod.UNCHANGED,
        s.shopItemsMod != Settings.ShopItemsMod.UNCHANGED,
        s.pickupItemsMod != Settings.PickupItemsMod.UNCHANGED,
    ).count { it }

    // Grupo 6: Regiones y ajustes globales
    val allowed = s.currentRestrictions?.toInt() ?: 7
    val g6 = buildList {
        listOf("Kanto", "Johto", "Hoenn").forEachIndexed { index, region ->
            val bit = 1 shl index
            add(toggle("gen-$region", "Permitir $region", (allowed and bit) != 0) { enable ->
                val next = if (enable) allowed or bit else allowed and bit.inv()
                if (next and 7 != 0) {
                    s.isLimitPokemon = (next and 7) != 7
                    s.currentRestrictions = GenRestrictions(next)
                }
            })
        }
        add(toggle("gen-relatives", "Incluir parientes evolutivos", (allowed and 128) != 0) { enable ->
            s.isLimitPokemon = true
            s.currentRestrictions = GenRestrictions(if (enable) allowed or 128 else allowed and 128.inv())
        })
        listOf(
            "misc-pc" to (MiscTweak.RANDOMIZE_PC_POTION to "Cambiar la poción del PC"),
            "misc-type-chart" to (MiscTweak.UPDATE_TYPE_EFFECTIVENESS to "Actualizar tabla de tipos"),
            "misc-names" to (MiscTweak.LOWER_CASE_POKEMON_NAMES to "Nombres en minúsculas"),
            "misc-tut" to (MiscTweak.RANDOMIZE_CATCHING_TUTORIAL to "Cambiar tutorial de captura"),
            "misc-lucky" to (MiscTweak.BAN_LUCKY_EGG to "Excluir Huevo Suerte de premios"),
        ).forEach { (id, pair) ->
            val (tweak, title) = pair
            val mask = tweak.value
            add(toggle(id, title, (s.currentMiscTweaks and mask) != 0) { enable ->
                s.currentMiscTweaks = if (enable) s.currentMiscTweaks or mask else s.currentMiscTweaks and mask.inv()
            })
        }
    }
    val g6Active = (if ((allowed and 7) != 7) 1 else 0) +
        listOf(
            MiscTweak.RANDOMIZE_PC_POTION,
            MiscTweak.UPDATE_TYPE_EFFECTIVENESS,
            MiscTweak.LOWER_CASE_POKEMON_NAMES,
            MiscTweak.RANDOMIZE_CATCHING_TUTORIAL,
            MiscTweak.BAN_LUCKY_EGG,
        ).count { (s.currentMiscTweaks and it.value) != 0 }

    return listOf(
        RandomGroup(0, "INICIALES Y FIJOS", "poke-ball", g0Active, g0),
        RandomGroup(1, "ENCUENTROS SALVAJES", "safari-ball", g1Active, g1),
        RandomGroup(2, "ENTRENADORES", "vs-seeker", g2Active, g2),
        RandomGroup(3, "POKÉMON Y EVOLUCIONES", "rare-candy", g3Active, g3),
        RandomGroup(4, "ATAQUES, MT Y TUTORES", "tm-case", g4Active, g4),
        RandomGroup(5, "OBJETOS Y TIENDAS", "amulet-coin", g5Active, g5),
        RandomGroup(6, "REGIONES Y EXTRA", "town-map", g6Active, g6),
    )
}

/** Resume en chips breves qué cambia una cadena de ajustes ZX (para revisión y solo lectura). */
internal fun summarizeRandomSettings(encoded: String): List<String> {
    val s = runCatching { ZxSettings.decode(encoded) }.getOrNull() ?: return listOf("Ajustes personalizados")
    return buildList {
        when (s.startersMod) {
            Settings.StartersMod.CUSTOM -> add("Iniciales elegidos")
            Settings.StartersMod.COMPLETELY_RANDOM -> add("Iniciales al azar")
            Settings.StartersMod.RANDOM_WITH_TWO_EVOLUTIONS -> add("Iniciales 3 fases")
            Settings.StartersMod.UNCHANGED -> Unit
        }
        when (s.wildPokemonMod) {
            Settings.WildPokemonMod.RANDOM -> add("Salvajes al azar")
            Settings.WildPokemonMod.AREA_MAPPING -> add("Salvajes por zona")
            Settings.WildPokemonMod.GLOBAL_MAPPING -> add("Salvajes por especie")
            Settings.WildPokemonMod.UNCHANGED -> Unit
        }
        when (s.trainersMod) {
            Settings.TrainersMod.UNCHANGED -> Unit
            Settings.TrainersMod.TYPE_THEMED,
            Settings.TrainersMod.TYPE_THEMED_ELITE4_GYMS -> add("Líderes temáticos")
            else -> add("Entrenadores al azar")
        }
        if (s.abilitiesMod != Settings.AbilitiesMod.UNCHANGED) add("Habilidades")
        if (s.typesMod != Settings.TypesMod.UNCHANGED) add("Tipos")
        if (s.evolutionsMod != Settings.EvolutionsMod.UNCHANGED) add("Evoluciones")
        if (s.movesetsMod != Settings.MovesetsMod.UNCHANGED) add("Ataques")
        if (s.tmsMod != Settings.TMsMod.UNCHANGED) add("MTs")
        if (s.fieldItemsMod != Settings.FieldItemsMod.UNCHANGED) add("Objetos suelo")
        if (s.shopItemsMod != Settings.ShopItemsMod.UNCHANGED) add("Tiendas juego")
        if ((s.currentMiscTweaks and MiscTweak.NATIONAL_DEX_AT_START.value) != 0) add("Pokédex Nac.")
        if ((s.currentMiscTweaks and MiscTweak.FASTEST_TEXT.value) != 0) add("Texto rápido")
        if (isEmpty()) add("Solo mejoras QoL")
    }
}
