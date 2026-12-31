package com.yurii.sip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

@Composable fun Today(p: Profile) {
    val c = LocalContext.current.applicationContext
    val dao = remember { Store.dao(c) }
    val scope = rememberCoroutineScope()
    val now by produceState(LocalDateTime.now()) { while (true) { delay(15_000); value = LocalDateTime.now() } }
    val date = Calc.day(now, p.wake).toString()
    val glasses by remember(date) { dao.glasses(date) }.collectAsState(emptyList())
    val drinks by remember(date) { dao.drinks(date) }.collectAsState(emptyList())
    val done = glasses.map { it.idx }.toSet()
    val since = Calc.sinceWake(now, p.wake)
    var espresso by remember { mutableStateOf(false) }
    fun log(type: String, dose: Float?, out: Float?, mg: Int) { scope.launch {
        dao.put(Day(date, p.target))
        dao.add(Drink(date = date, at = System.currentTimeMillis(), type = type, doseG = dose, yieldOut = out, caffeineMg = mg))
    } }
    val ml = done.count { it < p.target } * 250 + drinks.sumOf { (it.yieldOut ?: 0f).toInt() }
    val goal = p.target * 250
    val slots = Calc.slots(p)
    val next = slots.indices.firstOrNull { it !in done }
    val colors = MaterialTheme.colorScheme
    fun toggle(i: Int) { scope.launch {
        if (i in done) dao.remove(date, i)
        else { dao.put(Day(date, p.target)); dao.add(Glass(date, i, System.currentTimeMillis())) }
    } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        item { WaterCircle(ml / goal.toFloat(), "${ml * 100 / goal}%", stringResource(R.string.ml_of, ml, goal), Modifier.size(260.dp)) }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceEvenly) {
                DrinkButton(5, "30 / 60 ml", stringResource(R.string.log_espresso)) { espresso = true }
                DrinkButton(0, "250 ml", stringResource(R.string.drank), next != null) { next?.let { toggle(it) } }
                DrinkButton(6, "${Calc.TEA_ML} ml", stringResource(R.string.log_tea, Calc.TEA_ML)) {
                    log("TEA", null, Calc.TEA_ML.toFloat(), Calc.TEA_MG) }
            }
        }
        items(slots.indices.chunked(3)) { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                row.forEach { i ->
                    val isDone = i in done
                    val due = !isDone && since >= slots[i]
                    Surface({ toggle(i) }, Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                        color = if (isDone) colors.primary else colors.surfaceContainer,
                        contentColor = if (isDone) colors.onPrimary else colors.onSurface,
                        border = if (due) BorderStroke(2.dp, colors.primary) else null) {
                        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Glyph(if (isDone) 4 else 3, modifier = Modifier.size(30.dp))
                            Text(Calc.clock(p.wake + slots[i]), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(if (isDone) R.string.done else if (due) R.string.due else R.string.upcoming),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        item {
            val total = drinks.sumOf { it.caffeineMg }
            val limit = Calc.ceilingMg(p.age, p.weight)
            Panel {
                Text(stringResource(R.string.caffeine, total, limit), style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator({ (total / limit.toFloat()).coerceAtMost(1f) }, Modifier.fillMaxWidth().height(8.dp), trackColor = colors.background)
                if (total > limit) Text(stringResource(R.string.over))
                if (since > Calc.window(p) - 480) Text(stringResource(R.string.late))
                if (drinks.isNotEmpty()) Text(stringResource(R.string.pair), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.labelSmall)
                drinks.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (d.type == "TEA") stringResource(R.string.tea_row, d.caffeineMg)
                            else stringResource(R.string.esp_row, (d.yieldOut ?: 0f).toInt(), "${d.doseG}", d.caffeineMg), Modifier.weight(1f))
                        TextButton({ scope.launch { dao.remove(d) } }) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }
    if (espresso) {
        var dose by remember { mutableStateOf("18") }
        var volume by remember { mutableIntStateOf(30) }
        val d = dose.replace(',', '.').toFloatOrNull()?.takeIf { it in 1f..40f }
        AlertDialog({ espresso = false },
            confirmButton = { Button({ log("ESPRESSO", d, volume.toFloat(), Calc.espressoMg(d!!, p.mgPerG)); espresso = false },
                enabled = d != null) { Glyph(5); Text("  +$volume ml") } },
            title = { Text(stringResource(R.string.log_espresso)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to R.string.espresso, 60 to R.string.americano).forEach { (v, name) ->
                    FilterChip(volume == v, { volume = v }, { Text(stringResource(name) + ", $v ml") })
                }
                Field(stringResource(R.string.dose), dose) { dose = it }
                if (d != null) Text(stringResource(R.string.about, Calc.espressoMg(d, p.mgPerG)))
            } })
    }
}

@Composable fun Statistics(p: Profile) {
    val c = LocalContext.current.applicationContext
    val stats by remember { Store.dao(c).stats() }.collectAsState(emptyList())
    val today = Calc.day(LocalDateTime.now(), p.wake)
    val byDate = stats.associateBy { LocalDate.parse(it.date) }
    val met = byDate.filterValues { it.done * 250 + it.ml >= it.target * 250 }.keys
    val colors = MaterialTheme.colorScheme
    val week = (0L..6L).sumOf { byDate[today.minusDays(it)]?.done ?: 0 } / 7f
    val before = (7L..13L).sumOf { byDate[today.minusDays(it)]?.done ?: 0 } / 7f
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item {
            Panel {
                Text(stringResource(R.string.streak, Calc.streak(met, today)), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.avg, week, week - before))
            }
        }
        item {
            Panel {
                Text(stringResource(R.string.last14), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(180.dp), Arrangement.spacedBy(5.dp)) {
                    (13L downTo 0L).forEach { back ->
                        val d = today.minusDays(back)
                        val x = byDate[d]
                        val part = (((x?.done ?: 0) * 250 + (x?.ml ?: 0)) / ((x?.target ?: p.target) * 250f)).coerceIn(0f, 1f)
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.weight(1f).fillMaxWidth().background(colors.background, RoundedCornerShape(50)), Alignment.BottomCenter) {
                                if (part > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(part)
                                    .background(if (d in met) colors.primary else colors.secondary, RoundedCornerShape(50)))
                            }
                            Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        item { Text(stringResource(R.string.months), style = MaterialTheme.typography.titleMedium) }
        items(byDate.entries.groupBy { YearMonth.from(it.key) }.toList()) { (month, days) ->
            val elapsed = if (month == YearMonth.from(today)) today.dayOfMonth else month.lengthOfMonth()
            Panel {
                Text(stringResource(R.string.month_row, "$month", days.sumOf { it.value.done }, days.count { it.key in met }, elapsed))
                Text(stringResource(R.string.avg_mg, days.sumOf { it.value.mg } / days.size), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
