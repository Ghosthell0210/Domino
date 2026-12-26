package com.dominotactico.app.game

import com.dominotactico.app.model.*
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

object DominoRules {

    fun createDeck(): List<DominoTile> {
        val deck = ArrayList<DominoTile>(28)
        for (a in 0..6) {
            for (b in a..6) {
                deck.add(DominoTile(id = "$a-$b", a = a, b = b))
            }
        }
        return deck
    }

    /** Deterministic Mulberry32 PRNG matching the original web trainer */
    fun createSeededFloats(seed: Int): () -> Double {
        var t = seed.toUInt()
        return {
            t += 0x6D2B79F5u
            var r = ((t xor (t shr 15)) * (1u or t))
            r = r xor (r + ((r xor (r shr 7)) * (61u or r)))
            ((r xor (r shr 14)).toDouble()) / 4294967296.0
        }
    }

    fun sortHand(tiles: List<DominoTile>): List<DominoTile> =
        tiles.sortedWith(
            compareByDescending<DominoTile> { it.pips }
                .thenByDescending { it.b }
                .thenByDescending { it.a }
        )

    fun findDoubleSixHolder(hands: Map<Seat, List<DominoTile>>): Seat {
        for (seat in Seat.ORDER) {
            if (hands[seat]?.any { it.id == "6-6" } == true) {
                return seat
            }
        }
        return Seat.SOUTH
    }

    fun dealRound(
        seed: Int = 1042,
        mode: GameMode = GameMode.SOLO_4HANDS,
        startingRule: StartingRule = StartingRule.DOUBLE_SIX,
        scenarioPreset: ScenarioPreset = ScenarioPreset.STANDARD,
        rules: TraditionalRulesConfig = TraditionalRulesConfig()
    ): GameRoundState {
        val deck = createDeck()
        val byId = deck.associateBy { it.id }
        fun pick(ids: List<String>): List<DominoTile> =
            sortHand(ids.mapNotNull { byId[it] })

        val hands: Map<Seat, List<DominoTile>>
        val scenarioName: String

        when (scenarioPreset) {
            ScenarioPreset.TRANCA_DRILL -> {
                scenarioName = "Laboratorio: Cierre Táctico (Tranca)"
                hands = mapOf(
                    Seat.SOUTH to pick(listOf("6-6", "5-6", "4-6", "3-6", "2-6", "1-6", "0-6")),
                    Seat.EAST to pick(listOf("5-5", "4-5", "3-5", "2-5", "1-5", "0-5", "4-4")),
                    Seat.NORTH to pick(listOf("3-4", "2-4", "1-4", "0-4", "3-3", "2-3", "1-3")),
                    Seat.WEST to pick(listOf("0-3", "2-2", "1-2", "0-2", "1-1", "0-1", "0-0"))
                )
            }

            ScenarioPreset.CUADRE_DRILL -> {
                scenarioName = "Laboratorio: Cuadre con Compañero"
                hands = mapOf(
                    Seat.SOUTH to pick(listOf("6-6", "4-6", "2-6", "4-4", "2-4", "0-4", "1-2")),
                    Seat.EAST to pick(listOf("5-6", "3-6", "5-5", "3-5", "1-5", "3-3", "0-3")),
                    Seat.NORTH to pick(listOf("1-6", "0-6", "4-5", "3-4", "1-4", "2-2", "0-2")),
                    Seat.WEST to pick(listOf("2-5", "0-5", "2-3", "1-3", "1-1", "0-1", "0-0"))
                )
            }

            ScenarioPreset.DOUBLE_LOAD -> {
                scenarioName = "Laboratorio: Descarga de 4 Dobles"
                hands = mapOf(
                    Seat.SOUTH to pick(listOf("6-6", "5-5", "4-4", "3-3", "4-6", "3-5", "2-4")),
                    Seat.EAST to pick(listOf("2-2", "1-1", "5-6", "2-6", "1-5", "0-4", "1-3")),
                    Seat.NORTH to pick(listOf("0-0", "3-6", "1-6", "2-5", "0-5", "3-4", "2-3")),
                    Seat.WEST to pick(listOf("0-6", "4-5", "1-4", "0-3", "1-2", "0-2", "0-1"))
                )
            }

            ScenarioPreset.CAPICUA_DRILL -> {
                scenarioName = "Laboratorio: Paso Corrido y Capicúa"
                hands = mapOf(
                    Seat.SOUTH to pick(listOf("6-6", "5-6", "4-6", "3-6", "2-6", "1-6", "0-0")),
                    Seat.EAST to pick(listOf("5-5", "4-4", "3-3", "2-2", "1-1", "4-5", "3-5")),
                    Seat.NORTH to pick(listOf("0-6", "2-5", "1-5", "0-5", "3-4", "2-4", "1-4")),
                    Seat.WEST to pick(listOf("0-4", "2-3", "1-3", "0-3", "1-2", "0-2", "0-1"))
                )
            }

            ScenarioPreset.STANDARD -> {
                scenarioName = "Mesa #$seed"
                val rng = createSeededFloats(seed)
                val shuffled = deck.toMutableList()
                for (i in shuffled.lastIndex downTo 1) {
                    val j = (rng() * (i + 1)).toInt()
                    val tmp = shuffled[i]
                    shuffled[i] = shuffled[j]
                    shuffled[j] = tmp
                }
                hands = mapOf(
                    Seat.SOUTH to sortHand(shuffled.subList(0, 7)),
                    Seat.EAST to sortHand(shuffled.subList(7, 14)),
                    Seat.NORTH to sortHand(shuffled.subList(14, 21)),
                    Seat.WEST to sortHand(shuffled.subList(21, 28))
                )
            }
        }

        val starter = if (startingRule == StartingRule.DOUBLE_SIX) {
            findDoubleSixHolder(hands)
        } else {
            Seat.SOUTH
        }

        return GameRoundState(
            seed = seed,
            scenarioName = scenarioName,
            mode = mode,
            startingRule = startingRule,
            rules = rules,
            hands = hands,
            board = emptyList(),
            leftEnd = null,
            rightEnd = null,
            currentTurn = starter,
            consecutivePasses = 0,
            history = emptyList(),
            bonuses = emptyList(),
            lastCallout = null,
            outcome = null
        )
    }

    fun tileMatchesPip(tile: DominoTile, pip: Int): Boolean =
        tile.a == pip || tile.b == pip

    fun getLegalMoveOption(
        tile: DominoTile,
        leftEnd: Int?,
        rightEnd: Int?,
        startingRule: StartingRule
    ): LegalTileOption {
        if (leftEnd == null || rightEnd == null) {
            val allowedInitial = startingRule == StartingRule.FREE_START || tile.id == "6-6"
            return LegalTileOption(
                tile = tile,
                canPlayLeft = false,
                canPlayRight = false,
                isInitial = allowedInitial,
                validSides = if (allowedInitial) listOf(PlaySide.INITIAL) else emptyList()
            )
        }

        val canPlayLeft = tileMatchesPip(tile, leftEnd)
        val canPlayRight = tileMatchesPip(tile, rightEnd)
        val validSides = mutableListOf<PlaySide>()
        if (canPlayLeft) validSides.add(PlaySide.LEFT)
        if (canPlayRight && (!canPlayLeft || leftEnd != rightEnd)) {
            validSides.add(PlaySide.RIGHT)
        }

        return LegalTileOption(
            tile = tile,
            canPlayLeft = canPlayLeft,
            canPlayRight = canPlayRight,
            isInitial = false,
            validSides = validSides
        )
    }

    fun getLegalMovesForCurrentTurn(state: GameRoundState): List<LegalTileOption> {
        if (state.outcome != null) return emptyList()
        val hand = state.hands[state.currentTurn].orEmpty()
        return hand.map {
            getLegalMoveOption(it, state.leftEnd, state.rightEnd, state.startingRule)
        }.filter { it.validSides.isNotEmpty() }
    }

    fun countHandPips(tiles: List<DominoTile>): Int =
        tiles.sumOf { it.pips }

    fun isBoardLocked(
        hands: Map<Seat, List<DominoTile>>,
        leftEnd: Int?,
        rightEnd: Int?
    ): Boolean {
        if (leftEnd == null || rightEnd == null) return false
        for (seat in Seat.ORDER) {
            val hand = hands[seat].orEmpty()
            if (hand.any { tileMatchesPip(it, leftEnd) || tileMatchesPip(it, rightEnd) }) {
                return false
            }
        }
        return true
    }

    fun computeRoundOutcome(
        reason: EndReason,
        lastActor: Seat,
        hands: Map<Seat, List<DominoTile>>,
        isCapicua: Boolean = false,
        isChuchazo: Boolean = false,
        endBonusPoints: Int = 0
    ): RoundOutcome {
        val pipsBySeat = Seat.ORDER.associateWith { countHandPips(hands[it].orEmpty()) }
        val nsPips = (pipsBySeat[Seat.SOUTH] ?: 0) + (pipsBySeat[Seat.NORTH] ?: 0)
        val ewPips = (pipsBySeat[Seat.EAST] ?: 0) + (pipsBySeat[Seat.WEST] ?: 0)

        var winnerSeat = lastActor
        var winningTeam = lastActor.team

        if (reason == EndReason.TRANCA) {
            winningTeam = if (nsPips <= ewPips) Team.NS else Team.EW
            winnerSeat = Seat.ORDER
                .filter { it.team == winningTeam }
                .minByOrNull { pipsBySeat[it] ?: 0 }
                ?: if (winningTeam == Team.NS) Seat.SOUTH else Seat.EAST
        }

        val losingTeamPips = if (winningTeam == Team.NS) ewPips else nsPips
        val totalRemainingPips = nsPips + ewPips
        val basePoints = if (reason == EndReason.DOMINO) {
            losingTeamPips
        } else {
            max(losingTeamPips, totalRemainingPips / 2)
        }
        val pointsAwarded = basePoints + endBonusPoints

        val tags = mutableListOf<String>()
        if (isCapicua) tags.add("Capicúa +25")
        if (isChuchazo) tags.add("Chuchazo [0|0] +20")
        val suffix = if (tags.isNotEmpty()) " (${tags.joinToString(" · ")})" else ""

        val summary = if (reason == EndReason.DOMINO) {
            "¡Dominó de ${winnerSeat.shortName}$suffix! La ${winnerSeat.team.label} suma $pointsAwarded tantos."
        } else {
            val winPips = if (winningTeam == Team.NS) nsPips else ewPips
            "¡Juego Trancado! Gana ${winnerSeat.shortName} (${winnerSeat.team.label}) por menor conteo ($winPips vs $losingTeamPips pintas)."
        }

        return RoundOutcome(
            reason = reason,
            winnerSeat = winnerSeat,
            winningTeam = winningTeam,
            pipsBySeat = pipsBySeat,
            nsPips = nsPips,
            ewPips = ewPips,
            basePoints = basePoints,
            bonusPoints = endBonusPoints,
            pointsAwarded = pointsAwarded,
            isCapicua = isCapicua,
            isChuchazo = isChuchazo,
            summaryText = summary
        )
    }

    fun applyPlayTile(
        state: GameRoundState,
        tileId: String,
        requestedSide: PlaySide? = null
    ): GameRoundState {
        if (state.outcome != null) return state
        val seat = state.currentTurn
        val hand = state.hands[seat].orEmpty()
        val tile = hand.find { it.id == tileId } ?: return state

        val legal = getLegalMoveOption(tile, state.leftEnd, state.rightEnd, state.startingRule)
        if (legal.validSides.isEmpty()) return state

        val side = if (requestedSide != null && legal.validSides.contains(requestedSide)) {
            requestedSide
        } else {
            legal.validSides.first()
        }

        val moveIndex = state.history.size + 1
        val newLeftEnd: Int
        val newRightEnd: Int
        val placed: PlacedTile

        when {
            side == PlaySide.INITIAL || state.leftEnd == null || state.rightEnd == null -> {
                newLeftEnd = tile.a
                newRightEnd = tile.b
                placed = PlacedTile(
                    tile = tile,
                    playedBy = seat,
                    side = PlaySide.INITIAL,
                    leftPip = tile.a,
                    rightPip = tile.b,
                    moveIndex = moveIndex
                )
            }

            side == PlaySide.LEFT -> {
                val currentLeft = state.leftEnd
                val outwardLeft = if (tile.b == currentLeft) tile.a else tile.b
                newLeftEnd = outwardLeft
                newRightEnd = state.rightEnd
                placed = PlacedTile(
                    tile = tile,
                    playedBy = seat,
                    side = PlaySide.LEFT,
                    leftPip = outwardLeft,
                    rightPip = currentLeft,
                    moveIndex = moveIndex
                )
            }

            else -> {
                val currentRight = state.rightEnd
                val outwardRight = if (tile.a == currentRight) tile.b else tile.a
                newLeftEnd = state.leftEnd
                newRightEnd = outwardRight
                placed = PlacedTile(
                    tile = tile,
                    playedBy = seat,
                    side = PlaySide.RIGHT,
                    leftPip = currentRight,
                    rightPip = outwardRight,
                    moveIndex = moveIndex
                )
            }
        }

        val nextHand = hand.filter { it.id != tile.id }
        val nextHands = state.hands.toMutableMap().apply { put(seat, nextHand) }.toMap()
        val nextBoard = if (placed.side == PlaySide.LEFT) {
            listOf(placed) + state.board
        } else {
            state.board + placed
        }

        val newBonuses = state.bonuses.toMutableList()
        var triggeredBonus: BonusEvent? = null
        var callout: TableCalloutBanner? = null
        var isCapicua = false
        var isChuchazo = false
        var endBonusPoints = 0

        if (nextHand.isEmpty()) {
            val matchedBothEnds = !tile.isDouble &&
                state.leftEnd != null &&
                state.rightEnd != null &&
                state.leftEnd != state.rightEnd &&
                tileMatchesPip(tile, state.leftEnd) &&
                tileMatchesPip(tile, state.rightEnd)

            if (state.rules.capicuaBonus && matchedBothEnds) {
                isCapicua = true
                endBonusPoints += 25
                val cap = BonusEvent(
                    id = "capicua-$moveIndex",
                    moveIndex = moveIndex,
                    seat = seat,
                    team = seat.team,
                    type = BonusType.CAPICUA,
                    points = 25,
                    title = "¡CAPICÚA! +25 PTS",
                    detail = "${seat.shortName} remató con [${tile.a}|${tile.b}] cuadrando ambas puntas."
                )
                triggeredBonus = cap
                newBonuses.add(cap)
                callout = TableCalloutBanner(
                    id = cap.id,
                    title = "¡CAPICÚA! +25 TANTOS",
                    subtitle = "Remate de ${seat.shortName} con [${tile.a}|${tile.b}]",
                    tone = CalloutTone.GOLD
                )
            }

            if (state.rules.chuchazoBonus && tile.id == "0-0") {
                isChuchazo = true
                endBonusPoints += 20
                val ch = BonusEvent(
                    id = "chuchazo-$moveIndex",
                    moveIndex = moveIndex,
                    seat = seat,
                    team = seat.team,
                    type = BonusType.CHUCHAZO,
                    points = 20,
                    title = "¡CHUCHAZO [0|0]! +20 PTS",
                    detail = "${seat.shortName} cerró la mano con la Cochina [0|0]."
                )
                triggeredBonus = ch
                newBonuses.add(ch)
                callout = TableCalloutBanner(
                    id = ch.id,
                    title = "¡CHUCHAZO [0|0]! +20 TANTOS",
                    subtitle = "${seat.shortName} cerró con el Doble Blanco",
                    tone = CalloutTone.GOLD
                )
            }
        } else if (newLeftEnd == newRightEnd && placed.side != PlaySide.INITIAL && !tile.isDouble) {
            callout = TableCalloutBanner(
                id = "cuadre-$moveIndex",
                title = "¡CUADRE A $newLeftEnd-$newRightEnd!",
                subtitle = "${seat.shortName} cuadró ambas puntas al $newLeftEnd",
                tone = CalloutTone.EMERALD
            )
        }

        val record = MoveRecord(
            moveIndex = moveIndex,
            seat = seat,
            isPlay = true,
            tile = tile,
            side = placed.side,
            boardLeftBefore = state.leftEnd,
            boardRightBefore = state.rightEnd,
            boardLeftAfter = newLeftEnd,
            boardRightAfter = newRightEnd,
            bonusTriggered = triggeredBonus
        )

        val outcome: RoundOutcome? = when {
            nextHand.isEmpty() -> computeRoundOutcome(
                reason = EndReason.DOMINO,
                lastActor = seat,
                hands = nextHands,
                isCapicua = isCapicua,
                isChuchazo = isChuchazo,
                endBonusPoints = endBonusPoints
            )

            isBoardLocked(nextHands, newLeftEnd, newRightEnd) -> {
                callout = TableCalloutBanner(
                    id = "tranca-$moveIndex",
                    title = "¡JUEGO TRANCADO!",
                    subtitle = "Mesa cerrada en $newLeftEnd y $newRightEnd · Conteo de pintas",
                    tone = CalloutTone.GOLD
                )
                computeRoundOutcome(
                    reason = EndReason.TRANCA,
                    lastActor = seat,
                    hands = nextHands
                )
            }

            else -> null
        }

        return state.copy(
            hands = nextHands,
            board = nextBoard,
            leftEnd = newLeftEnd,
            rightEnd = newRightEnd,
            currentTurn = if (outcome != null) seat else seat.next(),
            consecutivePasses = 0,
            history = state.history + record,
            bonuses = newBonuses,
            lastCallout = callout,
            outcome = outcome
        )
    }

    fun applyPassTurn(state: GameRoundState): GameRoundState {
        if (state.outcome != null) return state
        if (getLegalMovesForCurrentTurn(state).isNotEmpty()) return state

        val seat = state.currentTurn
        val nextPasses = state.consecutivePasses + 1
        val moveIndex = state.history.size + 1

        val lastPlay = state.history.lastOrNull { it.isPlay }
        val newBonuses = state.bonuses.toMutableList()
        var triggeredBonus: BonusEvent? = null
        var callout = TableCalloutBanner(
            id = "pass-$moveIndex",
            title = "¡PASÓ ${seat.shortName.uppercase()}!",
            subtitle = "Fallo a las puntas ${state.leftEnd} y ${state.rightEnd}",
            tone = CalloutTone.SKY
        )

        if (lastPlay != null) {
            val actor = lastPlay.seat
            if (nextPasses == 1 && state.rules.primerPaseBonus && actor.team != seat.team) {
                val b = BonusEvent(
                    id = "pase-derecha-$moveIndex",
                    moveIndex = moveIndex,
                    seat = actor,
                    team = actor.team,
                    type = BonusType.PASE_DERECHA,
                    points = 10,
                    title = "¡PASE DE DERECHA! +10 PTS",
                    detail = "${actor.shortName} hizo pasar a ${seat.shortName}."
                )
                triggeredBonus = b
                newBonuses.add(b)
                callout = TableCalloutBanner(
                    id = b.id,
                    title = "¡PASE FORZADO! +10 TANTOS",
                    subtitle = "${actor.shortName} hizo pasar a ${seat.shortName}",
                    tone = CalloutTone.EMERALD
                )
            } else if (nextPasses == 3 && state.rules.pasoCorridoBonus) {
                val b = BonusEvent(
                    id = "paso-corrido-$moveIndex",
                    moveIndex = moveIndex,
                    seat = actor,
                    team = actor.team,
                    type = BonusType.PASO_CORRIDO,
                    points = 25,
                    title = "¡PASO CORRIDO! +25 PTS",
                    detail = "${actor.shortName} dio paso corrido a los 3 jugadores."
                )
                triggeredBonus = b
                newBonuses.add(b)
                callout = TableCalloutBanner(
                    id = b.id,
                    title = "¡PASO CORRIDO! +25 TANTOS",
                    subtitle = "Los 3 jugadores pasaron tras la ficha de ${actor.shortName}",
                    tone = CalloutTone.GOLD
                )
            }
        }

        val record = MoveRecord(
            moveIndex = moveIndex,
            seat = seat,
            isPlay = false,
            boardLeftBefore = state.leftEnd,
            boardRightBefore = state.rightEnd,
            boardLeftAfter = state.leftEnd,
            boardRightAfter = state.rightEnd,
            passedOnLeft = state.leftEnd,
            passedOnRight = state.rightEnd,
            bonusTriggered = triggeredBonus
        )

        val outcome = if (nextPasses >= 4) {
            computeRoundOutcome(EndReason.TRANCA, seat, state.hands)
        } else {
            null
        }

        return state.copy(
            currentTurn = if (outcome != null) seat else seat.next(),
            consecutivePasses = nextPasses,
            history = state.history + record,
            bonuses = newBonuses,
            lastCallout = callout,
            outcome = outcome
        )
    }

    fun swapTilesBetweenHands(
        state: GameRoundState,
        seatA: Seat,
        tileIdA: String,
        seatB: Seat,
        tileIdB: String
    ): GameRoundState {
        if (seatA == seatB) return state
        val handA = state.hands[seatA].orEmpty()
        val handB = state.hands[seatB].orEmpty()
        val tileA = handA.find { it.id == tileIdA } ?: return state
        val tileB = handB.find { it.id == tileIdB } ?: return state

        val nextHands = state.hands.toMutableMap().apply {
            put(seatA, sortHand(handA.map { if (it.id == tileIdA) tileB else it }))
            put(seatB, sortHand(handB.map { if (it.id == tileIdB) tileA else it }))
        }.toMap()

        val nextTurn = if (state.board.isEmpty() && state.startingRule == StartingRule.DOUBLE_SIX) {
            findDoubleSixHolder(nextHands)
        } else {
            state.currentTurn
        }

        return state.copy(
            hands = nextHands,
            currentTurn = nextTurn
        )
    }

    fun computeSuitStats(state: GameRoundState): List<SuitStat> {
        return (0..6).map { p ->
            var playedCount = 0
            for (placed in state.board) {
                if (placed.tile.a == p || placed.tile.b == p) {
                    playedCount++
                }
            }
            val passedSet = linkedSetOf<Seat>()
            for (rec in state.history) {
                if (!rec.isPlay && (rec.passedOnLeft == p || rec.passedOnRight == p)) {
                    passedSet.add(rec.seat)
                }
            }
            SuitStat(
                pip = p,
                playedCount = playedCount,
                remainingCount = 7 - playedCount,
                isDead = playedCount >= 7,
                passedSeats = passedSet.toList()
            )
        }
    }

    fun evaluateTacticalMoves(state: GameRoundState): List<TacticalHint> {
        val legalOptions = getLegalMovesForCurrentTurn(state)
        if (legalOptions.isEmpty()) return emptyList()

        val seat = state.currentTurn
        val hand = state.hands[seat].orEmpty()
        val partner = seat.partner
        val nextSeat = seat.next()
        val prevSeat = seat.previous()
        val suitStats = computeSuitStats(state)

        val partnerPlayedSuits = mutableSetOf<Int>()
        for (rec in state.history) {
            if (rec.seat == partner && rec.isPlay && rec.tile != null) {
                if (rec.side == PlaySide.LEFT && rec.boardLeftAfter != null) {
                    partnerPlayedSuits.add(rec.boardLeftAfter)
                } else if (rec.side == PlaySide.RIGHT && rec.boardRightAfter != null) {
                    partnerPlayedSuits.add(rec.boardRightAfter)
                }
            }
        }

        val rankedHints = mutableListOf<Pair<Double, TacticalHint>>()
        for (opt in legalOptions) {
            for (side in opt.validSides) {
                val tile = opt.tile
                val resultingLeft: Int
                val resultingRight: Int
                when {
                    side == PlaySide.INITIAL || state.leftEnd == null || state.rightEnd == null -> {
                        resultingLeft = tile.a
                        resultingRight = tile.b
                    }

                    side == PlaySide.LEFT -> {
                        resultingLeft = if (tile.b == state.leftEnd) tile.a else tile.b
                        resultingRight = state.rightEnd
                    }

                    else -> {
                        resultingLeft = state.leftEnd
                        resultingRight = if (tile.a == state.rightEnd) tile.b else tile.a
                    }
                }

                val remainingHand = hand.filter { it.id != tile.id }
                var score = 50.0
                val reasons = mutableListOf<String>()

                // 1. Immediate win & traditional bonuses
                if (remainingHand.isEmpty()) {
                    score += 100.0
                    val isCapicuaFinish = state.rules.capicuaBonus &&
                        !tile.isDouble &&
                        state.leftEnd != null &&
                        state.rightEnd != null &&
                        state.leftEnd != state.rightEnd &&
                        tileMatchesPip(tile, state.leftEnd) &&
                        tileMatchesPip(tile, state.rightEnd)

                    when {
                        isCapicuaFinish -> {
                            score += 25.0
                            reasons.add("¡Remate en CAPICÚA (+25)! Domina cerrando por ambas puntas.")
                        }

                        state.rules.chuchazoBonus && tile.id == "0-0" -> {
                            score += 20.0
                            reasons.add("¡Remate con CHUCHAZO [0|0] (+20)! Cierra con el Doble Blanco.")
                        }

                        else -> reasons.add("Domina la mano de inmediato cerrando sin fichas.")
                    }
                }

                // 2. Unloading doubles
                if (tile.isDouble) {
                    val companions = remainingHand.count { it.a == tile.a || it.b == tile.a }
                    score += 18 + tile.pips
                    if (companions >= 1) {
                        score += 8
                        reasons.add("Descarga el doble ${tile.id} con $companions ficha(s) de respaldo del ${tile.a}.")
                    } else {
                        reasons.add("Se libera del doble ${tile.id} (${tile.pips} pts) antes del cierre del ${tile.a}.")
                    }
                }

                // 3. Heavy tile unload
                if (tile.pips >= 8 && !tile.isDouble) {
                    score += (tile.pips * 1.4).roundToInt()
                    reasons.add("Descarga ficha pesada (${tile.pips} pintas) reduciendo riesgo en tranca.")
                } else if (tile.pips > 0) {
                    score += tile.pips
                }

                // 4. Suit control
                val outwardPip = when (side) {
                    PlaySide.LEFT -> resultingLeft
                    PlaySide.RIGHT -> resultingRight
                    PlaySide.INITIAL -> tile.b
                }
                val support = remainingHand.count { it.a == outwardPip || it.b == outwardPip }
                if (support >= 2) {
                    score += 12
                    reasons.add("Deja abierto el $outwardPip donde conservas mayoría ($support más en mano).")
                } else if (support == 0 && remainingHand.isNotEmpty() && !tile.isDouble) {
                    score -= 7
                    reasons.add("Atención: quedas fallo al $outwardPip tras abrir esa punta.")
                }

                // 5. Punish opponents' known passes
                val leftPassedByOpp = suitStats[resultingLeft].passedSeats.contains(nextSeat) ||
                    suitStats[resultingLeft].passedSeats.contains(prevSeat)
                val rightPassedByOpp = suitStats[resultingRight].passedSeats.contains(nextSeat) ||
                    suitStats[resultingRight].passedSeats.contains(prevSeat)
                if (leftPassedByOpp || rightPassedByOpp) {
                    score += 16
                    val targetPip = if (leftPassedByOpp) resultingLeft else resultingRight
                    reasons.add("Castiga fallo conocido rival dejando punta en $targetPip.")
                }

                // 6. Partner coordination
                if (suitStats[resultingLeft].passedSeats.contains(partner) &&
                    suitStats[resultingRight].passedSeats.contains(partner)
                ) {
                    score -= 14
                    reasons.add("Riesgo: ambas puntas ($resultingLeft y $resultingRight) incomodan al compañero.")
                } else if (partnerPlayedSuits.contains(resultingLeft) ||
                    partnerPlayedSuits.contains(resultingRight)
                ) {
                    score += 9
                    reasons.add("Apoya el palo iniciado por el compañero.")
                }

                // 7. Squaring ("Cuadrar")
                if (resultingLeft == resultingRight && side != PlaySide.INITIAL) {
                    val copies = remainingHand.count { it.a == resultingLeft || it.b == resultingLeft }
                    if (copies >= 1 || suitStats[resultingLeft].passedSeats.contains(nextSeat)) {
                        score += 14
                        reasons.add("Cuadra a $resultingLeft-$resultingLeft con control del palo.")
                    } else {
                        score -= 8
                        reasons.add("Cuadra a $resultingLeft-$resultingLeft sin respaldo propio.")
                    }
                }

                if (reasons.isEmpty()) {
                    reasons.add("Mantiene flexibilidad dejando puntas $resultingLeft y $resultingRight.")
                }

                val sideLabel = when (side) {
                    PlaySide.INITIAL -> "Salida"
                    PlaySide.LEFT -> "Izquierda (sobre ${state.leftEnd})"
                    PlaySide.RIGHT -> "Derecha (sobre ${state.rightEnd})"
                }

                rankedHints.add(
                    score to TacticalHint(
                        tile = tile,
                        side = side,
                        score = score.roundToInt().coerceIn(10, 99),
                        headline = "Jugar [${tile.a}|${tile.b}] · $sideLabel",
                        reasons = reasons,
                        resultingLeft = resultingLeft,
                        resultingRight = resultingRight
                    )
                )
            }
        }

        return rankedHints.sortedByDescending { it.first }.map { it.second }
    }

    /** Picks a bot move according to difficulty without blocking the main thread */
    fun pickBotMove(
        state: GameRoundState,
        difficulty: BotDifficulty,
        random: Random = Random.Default
    ): Pair<String, PlaySide>? {
        val hints = evaluateTacticalMoves(state)
        if (hints.isEmpty()) return null
        val chosen = when (difficulty) {
            BotDifficulty.EXPERT -> hints.first()
            BotDifficulty.MEDIUM -> {
                val poolSize = hints.size.coerceAtMost(2)
                if (poolSize > 1 && random.nextFloat() < 0.35f) hints[1] else hints[0]
            }

            BotDifficulty.EASY -> hints[random.nextInt(hints.size)]
        }
        return chosen.tile.id to chosen.side
    }
}
