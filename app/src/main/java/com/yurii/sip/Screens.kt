package com.yurii.sip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.count, count, p.target), style = MaterialTheme.typography.displayMedium)
                    Text(stringResource(R.string.water_ml, count * 250))
                }
                BlackCat(mood, Modifier.size(120.dp))
            }
            LinearProgressIndicator({ count / p.target.toFloat() }, Modifier.fillMaxWidth(), trackColor = Berry)
        }
        itemsIndexed(Calc.slots(p)) { i, offset ->
            val isDone = i in done
            val status = stringResource(if (isDone) R.string.done else if (since >= offset) R.string.due else R.string.upcoming)
            FilterChip(isDone, {
                scope.launch {
                    if (isDone) dao.remove(date, i)
                    else { dao.put(Day(date, p.target)); dao.add(Glass(date, i, System.currentTimeMillis())); happy++ }
                }
            }, { Text("${Calc.clock(p.wake + offset)}  $status", Modifier.padding(vertical = 14.dp)) },
                Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ espresso = true }) { Text(stringResource(R.string.log_espresso)) }
                OutlinedButton({ log("TEA", null, p.teaMl.toFloat(), p.teaMg) }) { Text(stringResource(R.string.log_tea, p.teaMl)) }
            }
        }
        item {
            val total = drinks.sumOf { it.caffeineMg }
            val limit = Calc.ceilingMg(p.age, p.weight)
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.caffeine, total, limit), style = MaterialTheme.typography.titleMedium)
                if (total > limit) Text(stringResource(R.string.over))
                if (since > Calc.window(p) - 480) Text(stringResource(R.string.late))
                if (drinks.isNotEmpty()) Text(stringResource(R.string.pair))
                Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodySmall)
            } }
        }
        items(drinks) { d ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (d.type == "TEA") stringResource(R.string.tea_row, d.caffeineMg) else stringResource(R.string.esp_row, "${d.doseG}", "${d.yieldOut}", d.caffeineMg), Modifier.weight(1f))
                TextButton({ scope.launch { dao.remove(d) } }) { Text(stringResource(R.string.delete)) }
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Text(stringResource(R.string.streak, Calc.streak(met, today)), style = MaterialTheme.typography.headlineMedium)
            val week = (0L..6L).sumOf { byDate[today.minusDays(it)]?.done ?: 0 } / 7f
            val before = (7L..13L).sumOf { byDate[today.minusDays(it)]?.done ?: 0 } / 7f
            Text(stringResource(R.string.avg, week, week - before))
            Text(stringResource(R.string.last14), style = MaterialTheme.typography.titleMedium)
        }
        items((0L..13L).map { today.minusDays(it) }) { d ->
            val s = byDate[d]
            Text("$d   ${s?.done ?: 0}/${s?.target ?: p.target}" + if (d in met) " ✓" else "")
            LinearProgressIndicator({ (s?.done ?: 0) / (s?.target ?: p.target).toFloat() }, Modifier.fillMaxWidth(), trackColor = Berry)
        }
        item { Text(stringResource(R.string.months), style = MaterialTheme.typography.titleMedium) }
        items(byDate.entries.groupBy { YearMonth.from(it.key) }.toList()) { (month, days) ->
            val elapsed = if (month == YearMonth.from(today)) today.dayOfMonth else month.lengthOfMonth()
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.month_row, "$month", days.sumOf { it.value.done }, days.count { it.key in met }, elapsed))
                Text(stringResource(R.string.avg_mg, days.sumOf { it.value.mg } / days.size), style = MaterialTheme.typography.bodySmall)
            } }
        }
    }
}
