package com.dominotactico.app.data

import android.content.Context
import android.util.Log
import com.dominotactico.app.model.*
import org.json.JSONArray
import org.json.JSONObject

data class SavedSession(
    val timeline: List<GameRoundState>,
    val timelineIndex: Int,
    val baseScore: SessionScore,
    val sessionScore: SessionScore,
    val seedCounter: Int
)

/**
 * Local persistence via SharedPreferences + built-in org.json (zero extra libraries, 100% offline).
 */
class GameStorage(context: Context) {
    private val prefs = context.getSharedPreferences("domino_tactico_prefs", Context.MODE_PRIVATE)

    fun savePreferences(p: AppPreferences) {
        val json = JSONObject().apply {
            put("mode", p.mode.name)
            put("startingRule", p.startingRule.name)
            put("scenarioPreset", p.scenarioPreset.name)
            put("coloredPips", p.coloredPips)
            put("soundEnabled", p.soundEnabled)
            put("hapticsEnabled", p.hapticsEnabled)
            put("revealBotHands", p.revealBotHands)
            put("tileScaleMode", p.tileScaleMode.name)
            put("botDifficulty", p.botDifficulty.name)
            put("botSpeed", p.botSpeed.name)
            put("rules", JSONObject().apply {
                put("capicuaBonus", p.rules.capicuaBonus)
                put("pasoCorridoBonus", p.rules.pasoCorridoBonus)
                put("primerPaseBonus", p.rules.primerPaseBonus)
                put("chuchazoBonus", p.rules.chuchazoBonus)
                put("targetScore", p.rules.targetScore)
            })
        }
        prefs.edit().putString(KEY_PREFS, json.toString()).apply()
    }

    fun loadPreferences(): AppPreferences {
        val raw = prefs.getString(KEY_PREFS, null) ?: return AppPreferences()
        return try {
            val o = JSONObject(raw)
            val r = o.optJSONObject("rules")
            val rules = TraditionalRulesConfig(
                capicuaBonus = r?.optBoolean("capicuaBonus", true) ?: true,
                pasoCorridoBonus = r?.optBoolean("pasoCorridoBonus", true) ?: true,
                primerPaseBonus = r?.optBoolean("primerPaseBonus", true) ?: true,
                chuchazoBonus = r?.optBoolean("chuchazoBonus", true) ?: true,
                targetScore = r?.optInt("targetScore", 100) ?: 100
            )
            AppPreferences(
                mode = safeEnum(o.optString("mode"), GameMode.SOLO_4HANDS),
                startingRule = safeEnum(o.optString("startingRule"), StartingRule.DOUBLE_SIX),
                scenarioPreset = safeEnum(o.optString("scenarioPreset"), ScenarioPreset.STANDARD),
                rules = rules,
                coloredPips = o.optBoolean("coloredPips", true),
                soundEnabled = o.optBoolean("soundEnabled", true),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                revealBotHands = o.optBoolean("revealBotHands", false),
                tileScaleMode = safeEnum(o.optString("tileScaleMode"), TileScaleMode.AUTO),
                botDifficulty = safeEnum(o.optString("botDifficulty"), BotDifficulty.EXPERT),
                botSpeed = safeEnum(o.optString("botSpeed"), BotSpeed.NORMAL)
            )
        } catch (e: Exception) {
            Log.w("GameStorage", "Error al leer preferencias guardadas: ${e.message}")
            AppPreferences()
        }
    }

    fun hasSavedSession(): Boolean = prefs.contains(KEY_SESSION)

    fun saveSession(session: SavedSession) {
        try {
            val timelineJson = JSONArray()
            session.timeline.forEach { timelineJson.put(encodeRoundState(it)) }
            val root = JSONObject().apply {
                put("timeline", timelineJson)
                put("timelineIndex", session.timelineIndex)
                put("seedCounter", session.seedCounter)
                put("baseScoreNs", session.baseScore.ns)
                put("baseScoreEw", session.baseScore.ew)
                put("baseHandsPlayed", session.baseScore.handsPlayed)
                put("scoreNs", session.sessionScore.ns)
                put("scoreEw", session.sessionScore.ew)
                put("handsPlayed", session.sessionScore.handsPlayed)
            }
            prefs.edit().putString(KEY_SESSION, root.toString()).apply()
        } catch (e: Exception) {
            Log.w("GameStorage", "No se pudo autoguardar la partida: ${e.message}")
        }
    }

    fun loadSession(): SavedSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val root = JSONObject(raw)
            val arr = root.getJSONArray("timeline")
            val timeline = (0 until arr.length()).map { decodeRoundState(arr.getJSONObject(it)) }
            if (timeline.isEmpty()) return null
            val idx = root.optInt("timelineIndex", timeline.lastIndex)
                .coerceIn(0, timeline.lastIndex)
            val loadedScore = SessionScore(
                ns = root.optInt("scoreNs", 0),
                ew = root.optInt("scoreEw", 0),
                handsPlayed = root.optInt("handsPlayed", 0)
            )
            val loadedBaseScore = if (root.has("baseScoreNs") && root.has("baseScoreEw")) {
                SessionScore(
                    ns = root.optInt("baseScoreNs", 0),
                    ew = root.optInt("baseScoreEw", 0),
                    handsPlayed = root.optInt("baseHandsPlayed", 0)
                )
            } else {
                val activeOutcome = timeline[idx].outcome
                if (activeOutcome != null) {
                    SessionScore(
                        ns = (loadedScore.ns - if (activeOutcome.winningTeam == Team.NS) activeOutcome.pointsAwarded else 0).coerceAtLeast(0),
                        ew = (loadedScore.ew - if (activeOutcome.winningTeam == Team.EW) activeOutcome.pointsAwarded else 0).coerceAtLeast(0),
                        handsPlayed = (loadedScore.handsPlayed - 1).coerceAtLeast(0)
                    )
                } else {
                    loadedScore
                }
            }
            SavedSession(
                timeline = timeline,
                timelineIndex = idx,
                baseScore = loadedBaseScore,
                sessionScore = loadedScore,
                seedCounter = root.optInt("seedCounter", 1042)
            )
        } catch (e: Exception) {
            Log.w("GameStorage", "Partida guardada corrupta o incompatible: ${e.message}")
            clearSession()
            null
        }
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    private fun encodeTile(t: DominoTile) = JSONObject().apply {
        put("id", t.id)
        put("a", t.a)
        put("b", t.b)
    }

    private fun decodeTile(o: JSONObject) = DominoTile(
        id = o.getString("id"),
        a = o.getInt("a"),
        b = o.getInt("b")
    )

    private fun encodeBonus(b: BonusEvent) = JSONObject().apply {
        put("id", b.id)
        put("moveIndex", b.moveIndex)
        put("seat", b.seat.name)
        put("team", b.team.name)
        put("type", b.type.name)
        put("points", b.points)
        put("title", b.title)
        put("detail", b.detail)
    }

    private fun decodeBonus(o: JSONObject) = BonusEvent(
        id = o.getString("id"),
        moveIndex = o.getInt("moveIndex"),
        seat = safeEnum(o.getString("seat"), Seat.SOUTH),
        team = safeEnum(o.getString("team"), Team.NS),
        type = safeEnum(o.getString("type"), BonusType.CAPICUA),
        points = o.getInt("points"),
        title = o.getString("title"),
        detail = o.getString("detail")
    )

    private fun encodeRoundState(s: GameRoundState): JSONObject {
        val handsObj = JSONObject()
        Seat.ORDER.forEach { seat ->
            val arr = JSONArray()
            s.hands[seat].orEmpty().forEach { arr.put(encodeTile(it)) }
            handsObj.put(seat.name, arr)
        }

        val boardArr = JSONArray()
        s.board.forEach { p ->
            boardArr.put(JSONObject().apply {
                put("tile", encodeTile(p.tile))
                put("playedBy", p.playedBy.name)
                put("side", p.side.name)
                put("leftPip", p.leftPip)
                put("rightPip", p.rightPip)
                put("moveIndex", p.moveIndex)
            })
        }

        val historyArr = JSONArray()
        s.history.forEach { r ->
            historyArr.put(JSONObject().apply {
                put("moveIndex", r.moveIndex)
                put("seat", r.seat.name)
                put("isPlay", r.isPlay)
                if (r.tile != null) put("tile", encodeTile(r.tile))
                if (r.side != null) put("side", r.side.name)
                if (r.boardLeftBefore != null) put("blb", r.boardLeftBefore)
                if (r.boardRightBefore != null) put("brb", r.boardRightBefore)
                if (r.boardLeftAfter != null) put("bla", r.boardLeftAfter)
                if (r.boardRightAfter != null) put("bra", r.boardRightAfter)
                if (r.passedOnLeft != null) put("pol", r.passedOnLeft)
                if (r.passedOnRight != null) put("por", r.passedOnRight)
                if (r.bonusTriggered != null) put("bonus", encodeBonus(r.bonusTriggered))
            })
        }

        val bonusesArr = JSONArray()
        s.bonuses.forEach { bonusesArr.put(encodeBonus(it)) }

        return JSONObject().apply {
            put("seed", s.seed)
            put("scenarioName", s.scenarioName)
            put("mode", s.mode.name)
            put("startingRule", s.startingRule.name)
            put("rules", JSONObject().apply {
                put("capicuaBonus", s.rules.capicuaBonus)
                put("pasoCorridoBonus", s.rules.pasoCorridoBonus)
                put("primerPaseBonus", s.rules.primerPaseBonus)
                put("chuchazoBonus", s.rules.chuchazoBonus)
                put("targetScore", s.rules.targetScore)
            })
            put("hands", handsObj)
            put("board", boardArr)
            if (s.leftEnd != null) put("leftEnd", s.leftEnd)
            if (s.rightEnd != null) put("rightEnd", s.rightEnd)
            put("currentTurn", s.currentTurn.name)
            put("consecutivePasses", s.consecutivePasses)
            put("history", historyArr)
            put("bonuses", bonusesArr)
            if (s.lastCallout != null) {
                put("callout", JSONObject().apply {
                    put("id", s.lastCallout.id)
                    put("title", s.lastCallout.title)
                    put("subtitle", s.lastCallout.subtitle)
                    put("tone", s.lastCallout.tone.name)
                })
            }
            if (s.outcome != null) {
                val pObj = JSONObject()
                s.outcome.pipsBySeat.forEach { (seat, pts) -> pObj.put(seat.name, pts) }
                put("outcome", JSONObject().apply {
                    put("reason", s.outcome.reason.name)
                    put("winnerSeat", s.outcome.winnerSeat.name)
                    put("winningTeam", s.outcome.winningTeam.name)
                    put("pipsBySeat", pObj)
                    put("nsPips", s.outcome.nsPips)
                    put("ewPips", s.outcome.ewPips)
                    put("basePoints", s.outcome.basePoints)
                    put("bonusPoints", s.outcome.bonusPoints)
                    put("pointsAwarded", s.outcome.pointsAwarded)
                    put("isCapicua", s.outcome.isCapicua)
                    put("isChuchazo", s.outcome.isChuchazo)
                    put("summaryText", s.outcome.summaryText)
                })
            }
        }
    }

    private fun decodeRoundState(o: JSONObject): GameRoundState {
        val rObj = o.getJSONObject("rules")
        val rules = TraditionalRulesConfig(
            capicuaBonus = rObj.optBoolean("capicuaBonus", true),
            pasoCorridoBonus = rObj.optBoolean("pasoCorridoBonus", true),
            primerPaseBonus = rObj.optBoolean("primerPaseBonus", true),
            chuchazoBonus = rObj.optBoolean("chuchazoBonus", true),
            targetScore = rObj.optInt("targetScore", 100)
        )

        val handsObj = o.getJSONObject("hands")
        val hands = Seat.ORDER.associateWith { seat ->
            val arr = handsObj.optJSONArray(seat.name) ?: JSONArray()
            (0 until arr.length()).map { decodeTile(arr.getJSONObject(it)) }
        }

        val boardArr = o.getJSONArray("board")
        val board = (0 until boardArr.length()).map { idx ->
            val p = boardArr.getJSONObject(idx)
            PlacedTile(
                tile = decodeTile(p.getJSONObject("tile")),
                playedBy = safeEnum(p.getString("playedBy"), Seat.SOUTH),
                side = safeEnum(p.getString("side"), PlaySide.INITIAL),
                leftPip = p.getInt("leftPip"),
                rightPip = p.getInt("rightPip"),
                moveIndex = p.getInt("moveIndex")
            )
        }

        val historyArr = o.getJSONArray("history")
        val history = (0 until historyArr.length()).map { idx ->
            val r = historyArr.getJSONObject(idx)
            MoveRecord(
                moveIndex = r.getInt("moveIndex"),
                seat = safeEnum(r.getString("seat"), Seat.SOUTH),
                isPlay = r.getBoolean("isPlay"),
                tile = r.optJSONObject("tile")?.let { decodeTile(it) },
                side = if (!r.isNull("side")) safeEnum(r.getString("side"), PlaySide.INITIAL) else null,
                boardLeftBefore = if (!r.isNull("blb")) r.getInt("blb") else null,
                boardRightBefore = if (!r.isNull("brb")) r.getInt("brb") else null,
                boardLeftAfter = if (!r.isNull("bla")) r.getInt("bla") else null,
                boardRightAfter = if (!r.isNull("bra")) r.getInt("bra") else null,
                passedOnLeft = if (!r.isNull("pol")) r.getInt("pol") else null,
                passedOnRight = if (!r.isNull("por")) r.getInt("por") else null,
                bonusTriggered = r.optJSONObject("bonus")?.let { decodeBonus(it) }
            )
        }

        val bonusesArr = o.getJSONArray("bonuses")
        val bonuses = (0 until bonusesArr.length()).map { decodeBonus(bonusesArr.getJSONObject(it)) }

        val callout = o.optJSONObject("callout")?.let { c ->
            TableCalloutBanner(
                id = c.getString("id"),
                title = c.getString("title"),
                subtitle = c.getString("subtitle"),
                tone = safeEnum(c.getString("tone"), CalloutTone.EMERALD)
            )
        }

        val outcome = o.optJSONObject("outcome")?.let { out ->
            val pObj = out.getJSONObject("pipsBySeat")
            val pipsMap = Seat.ORDER.associateWith { pObj.optInt(it.name, 0) }
            RoundOutcome(
                reason = safeEnum(out.getString("reason"), EndReason.DOMINO),
                winnerSeat = safeEnum(out.getString("winnerSeat"), Seat.SOUTH),
                winningTeam = safeEnum(out.getString("winningTeam"), Team.NS),
                pipsBySeat = pipsMap,
                nsPips = out.getInt("nsPips"),
                ewPips = out.getInt("ewPips"),
                basePoints = out.getInt("basePoints"),
                bonusPoints = out.getInt("bonusPoints"),
                pointsAwarded = out.getInt("pointsAwarded"),
                isCapicua = out.optBoolean("isCapicua", false),
                isChuchazo = out.optBoolean("isChuchazo", false),
                summaryText = out.getString("summaryText")
            )
        }

        return GameRoundState(
            seed = o.getInt("seed"),
            scenarioName = o.getString("scenarioName"),
            mode = safeEnum(o.getString("mode"), GameMode.SOLO_4HANDS),
            startingRule = safeEnum(o.getString("startingRule"), StartingRule.DOUBLE_SIX),
            rules = rules,
            hands = hands,
            board = board,
            leftEnd = if (!o.isNull("leftEnd")) o.getInt("leftEnd") else null,
            rightEnd = if (!o.isNull("rightEnd")) o.getInt("rightEnd") else null,
            currentTurn = safeEnum(o.getString("currentTurn"), Seat.SOUTH),
            consecutivePasses = o.getInt("consecutivePasses"),
            history = history,
            bonuses = bonuses,
            lastCallout = callout,
            outcome = outcome
        )
    }

    private inline fun <reified T : Enum<T>> safeEnum(value: String?, fallback: T): T {
        if (value.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(value) }.getOrDefault(fallback)
    }

    private companion object {
        const val KEY_PREFS = "prefs_json"
        const val KEY_SESSION = "saved_session_json"
    }
}
