package fr.rafu.ooty

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The evening routine. Same steps and same storage keys as assets/index.html. */
object Routine {
    data class Step(val time: String, val title: String, val desc: String) {
        val local: LocalTime get() = LocalTime.parse(time)
    }

    val FULL = listOf(
        Step("13:00", "Dernier café", "Plus de caféine après, thé et cola compris."),
        Step("21:00", "Fin du sport intense", "Après, seulement de la mobilité douce."),
        Step("22:00", "Dîner terminé", "Léger si tard : riz, dal, poisson. Pas de gros volume."),
        Step("22:45", "Douche tiède", "Clim vers 24°C, chambre sombre, lumières basses."),
        Step("23:00", "Téléphone hors du lit", "En charge loin du lit. 10 min de mobilité douce."),
        Step("23:15", "Respiration 4–6", "Inspire 4 s, expire 6 s, pendant 5 min."),
        Step("23:30", "Au lit", "Lecture papier si besoin. Lumière éteinte avant minuit."),
        Step("07:30", "Lever fixe", "10 min de lumière dehors, eau, petit-déj."),
    )
    val MIN = listOf(
        Step("23:45", "Téléphone hors du lit", "Même si tu rentres tard. Non négociable."),
        Step("23:50", "Eau fraîche", "Douche tiède, ou au moins visage et pieds."),
        Step("23:55", "Respiration au lit", "5 min, inspire 4 s, expire 6 s."),
        Step("07:30", "Lever fixe", "Pas de grasse mat pour compenser."),
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("routine", Context.MODE_PRIVATE)

    /** Raw JSON strings, shared with the page through the JS bridge. */
    fun get(ctx: Context, k: String): String? = prefs(ctx).getString(k, null)
    fun set(ctx: Context, k: String, v: String) = prefs(ctx).edit().putString(k, v).apply()

    /** An evening runs from noon to noon. */
    fun dayKey(now: LocalDateTime): String {
        val d = if (now.hour < 12) now.toLocalDate().minusDays(1) else now.toLocalDate()
        return d.toString()
    }

    fun mode(ctx: Context): String = get(ctx, "rs-mode")?.trim('"') ?: "full"
    fun setMode(ctx: Context, m: String) = set(ctx, "rs-mode", "\"$m\"")
    fun steps(ctx: Context) = if (mode(ctx) == "min") MIN else FULL

    private fun doneKey(ctx: Context, now: LocalDateTime) = "rs-${mode(ctx)}-${dayKey(now)}"

    fun done(ctx: Context, now: LocalDateTime): Set<Int> = try {
        val a = JSONArray(get(ctx, doneKey(ctx, now)) ?: "[]")
        (0 until a.length()).map { a.getInt(it) }.toSet()
    } catch (_: Exception) { emptySet() }

    fun markDone(ctx: Context, now: LocalDateTime, i: Int) {
        val d = done(ctx, now) + i
        set(ctx, doneKey(ctx, now), JSONArray(d.toList()).toString())
    }

    /** Minutes in the noon-to-noon evening: before noon counts as the next day. */
    fun shifted(t: LocalTime): Int {
        val m = t.hour * 60 + t.minute
        return if (m < 12 * 60) m + 1440 else m
    }

    fun current(ctx: Context, now: LocalDateTime): Int {
        val steps = steps(ctx)
        val d = done(ctx, now)
        val nm = shifted(now.toLocalTime())
        val i = steps.indices.firstOrNull { it !in d && shifted(steps[it].local) + 30 >= nm }
        return i ?: steps.indices.firstOrNull { it !in d } ?: -1
    }

    fun bedTime(ctx: Context): LocalTime = LocalTime.parse(if (mode(ctx) == "min") "23:55" else "23:30")

    /** Next moment the widget must change: the next step time, or noon (new evening). */
    fun nextTick(ctx: Context, now: LocalDateTime): Pair<LocalDateTime, Int> {
        val cands = steps(ctx).mapIndexed { i, s -> at(now, s.local) to i } + (at(now, LocalTime.NOON) to -1)
        return cands.minBy { it.first }
    }

    private fun at(now: LocalDateTime, t: LocalTime): LocalDateTime {
        val today = LocalDate.from(now).atTime(t)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }
}
