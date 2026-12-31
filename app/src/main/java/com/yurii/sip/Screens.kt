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
    var happy by remember { mutableIntStateOf(0) }
    var cheering by remember { mutableStateOf(false) }
    LaunchedEffect(happy) { if (happy > 0) { cheering = true; delay(2500); cheering = false } }
    var espresso by remember { mutableStateOf(false) }
    val recent = drinks.any { it.type == "ESPRESSO" && System.currentTimeMillis() - it.at < 30 * 60_000 }
    val mood = when {
        cheering -> Mood.HAPPY
        since > Calc.window(p) - 60 -> Mood.SLEEPY
        recent -> Mood.ALERT
        else -> Mood.IDLE
    }
    fun log(type: String, dose: Float?, out: Float?, mg: Int) { scope.launch {
        dao.put(Day(date, p.target))
        dao.add(Drink(date = date, at = System.currentTimeMillis(), type = type, doseG = dose, yieldOut = out, caffeineMg = mg))
    } }
    val count = done.count { it < p.target }
    val slots = Calc.slots(p)
    val next = slots.indices.firstOrNull { it !in done }
    val progress by animateFloatAsState(count / p.target.toFloat(), tween(800), label = "ring")
    val colors = MaterialTheme.colorScheme
    fun toggle(i: Int) { scope.launch {
        if (i in done) dao.remove(date, i)
        else { dao.put(Day(date, p.target)); dao.add(Glass(date, i, System.currentTimeMillis())); happy++ }
    } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                    val w = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(colors.surfaceContainer, 135f, 270f, false, style = w)
                    if (progress > 0f) drawArc(colors.primary, 135f, 270f * progress, false, style = w)
                }
                BlackCat(mood, Modifier.size(160.dp))
                Text(stringResource(R.string.count, count, p.target), Modifier.align(Alignment.BottomCenter),
                    style = MaterialTheme.typography.headlineMedium)
            }
        }
        item { Text(stringResource(R.string.water_ml, count * 250), color = colors.onBackground.copy(alpha = 0.7f)) }
        item {
            Button({ next?.let { toggle(it) } }, Modifier.fillMaxWidth().height(64.dp), enabled = next != null) {
                Text(if (next == null) stringResource(R.string.all_done)
                    else stringResource(R.string.drink_btn, Calc.clock(p.wake + slots[next])), style = MaterialTheme.typography.titleMedium)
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
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(10.dp)) {
                FilledTonalButton({ espresso = true }, Modifier.weight(1f).height(56.dp)) { Text(stringResource(R.string.log_espresso), textAlign = TextAlign.Center) }
                FilledTonalButton({ log("TEA", null, p.teaMl.toFloat(), p.teaMg) }, Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.log_tea, p.teaMl), textAlign = TextAlign.Center) }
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
                            else stringResource(R.string.esp_row, "${d.doseG}", "${d.yieldOut}", d.caffeineMg), Modifier.weight(1f))
                        TextButton({ scope.launch { dao.remove(d) } }) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }
    if (espresso) {
        var dose by remember { mutableStateOf("18") }
        var out by remember { mutableStateOf("36") }
        val d = dose.replace(',', '.').toFloatOrNull()?.takeIf { it in 1f..40f }
        val y = out.replace(',', '.').toFloatOrNull()?.takeIf { it in 1f..200f }
        AlertDialog({ espresso = false },
            confirmButton = { Button({ log("ESPRESSO", d, y, Calc.espressoMg(d!!, p.mgPerG)); espresso = false },
                enabled = d != null && y != null) { Text(stringResource(R.string.log_espresso)) } },
            title = { Text(stringResource(R.string.espresso)) },
            text = { Column {
                Field(stringResource(R.string.dose), dose) { dose = it }
                Field(stringResource(R.string.yield_out), out) { out = it }
                if (d != null) Text(stringResource(R.string.about, Calc.espressoMg(d, p.mgPerG)))
            } })
    }
}

@Composable fun Statistics(p: Profile) {
    val c = LocalContext.current.applicationContext
    val stats by remember { Store.dao(c).stats() }.collectAsState(emptyList())
    val today = Calc.day(LocalDateTime.now(), p.wake)
    val byDate = stats.associateBy { LocalDate.parse(it.date) }
    val met = byDate.filterValues { it.done >= it.target }.keys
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
                        val part = ((x?.done ?: 0) / (x?.target ?: p.target).toFloat()).coerceIn(0f, 1f)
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
