package com.yurii.sip
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

@Composable fun Today(p: Profile) {
    val c = LocalContext.current.applicationContext
    val locale = LocalConfiguration.current.locales[0]
    val dao = remember { Store.dao(c) }
    val scope = rememberCoroutineScope()
    val now by produceState(LocalDateTime.now()) { while (true) { delay(15_000); value = LocalDateTime.now() } }
    val day = Calc.day(now, p.wake)
    val date = day.toString()
    val glasses by remember(date) { dao.glasses(date) }.collectAsState(emptyList())
    val drinks by remember(date) { dao.drinks(date) }.collectAsState(emptyList())
    val done = glasses.map { it.idx }.toSet()
    val since = Calc.sinceWake(now, p.wake)
    var espresso by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var pour by remember { mutableIntStateOf(0) }
    var stream by remember { mutableStateOf(Color(0xFF8DB2EE)) }
    fun log(type: String, dose: Float?, out: Float?, mg: Int) { scope.launch {
        dao.put(Day(date, p.target))
        dao.add(Drink(date = date, at = System.currentTimeMillis(), type = type, doseG = dose, yieldOut = out, caffeineMg = mg))
    } }
    val ml = done.count { it < p.target } * 250 + drinks.sumOf { (it.yieldOut ?: 0f).toInt() }
    val goal = p.target * 250
    val slots = Calc.slots(p)
    val next = slots.indices.firstOrNull { it !in done }
    fun toggle(i: Int) {
        if (i !in done) { stream = Color(0xFF8DB2EE); pour++ }
        scope.launch {
            if (i in done) dao.remove(date, i)
            else { dao.put(Day(date, p.target)); dao.add(Glass(date, i, System.currentTimeMillis())) }
        }
    }
    val total = drinks.sumOf { it.caffeineMg }
    val limit = Calc.ceilingMg(p.age, p.weight)
    val strip = rememberLazyListState()
    LaunchedEffect(next) { strip.animateScrollToItem(((next ?: 0) - 2).coerceAtLeast(0)) }

    Column(Modifier.fillMaxSize().padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.today), style = MaterialTheme.typography.headlineMedium)
                Text(day.format(DateTimeFormatter.ofPattern("d MMMM", locale)), color = Violet.copy(alpha = 0.7f))
            }
            Surface({ info = true }, shape = CircleShape, color = Color(0x22FFFFFF), contentColor = Color.White) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Glyph(5)
                    Text("$total / $limit mg" + if (total > limit || (total > 0 && since > Calc.window(p) - 480)) " !" else "")
                }
            }
        }
        Jar(ml / goal.toFloat(), pour, stream, Modifier.weight(1f).fillMaxWidth())
        Text("${ml * 100 / goal}%", style = MaterialTheme.typography.displayMedium)
        Text(stringResource(R.string.ml_of, ml, goal), color = Violet.copy(alpha = 0.7f))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            Orb(stringResource(R.string.log_espresso), false, 56.dp, onClick = { espresso = true }) { Glyph(5) }
            Orb(stringResource(R.string.drank), next != null, 68.dp, enabled = next != null, onClick = { next?.let { toggle(it) } }) {
                Glyph(0, modifier = Modifier.size(32.dp)) }
            Orb(stringResource(R.string.log_tea, Calc.TEA_ML), false, 56.dp, onClick = {
                stream = Color(0xFFC9822F); pour++; log("TEA", null, Calc.TEA_ML.toFloat(), Calc.TEA_MG) }) { Glyph(6) }
        }
        LazyRow(Modifier.fillMaxWidth(), strip, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(slots.indices.toList()) { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Orb(Calc.clock(p.wake + slots[i]), i in done, 46.dp, ring = i !in done && since >= slots[i], onClick = { toggle(i) }) { Glyph(0) }
                    Text(Calc.clock(p.wake + slots[i]), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        LazyRow(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(drinks.asReversed(), key = { it.id }) { d ->
                val remove = stringResource(R.string.delete)
                Surface({ scope.launch { dao.remove(d) } }, shape = CircleShape, color = Color(0x22FFFFFF), contentColor = Color.White) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Glyph(if (d.type == "TEA") 6 else 5, modifier = Modifier.size(20.dp))
                        Text("${(d.yieldOut ?: 0f).toInt()} ml   ✕ $remove", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
    if (info) AlertDialog({ info = false }, confirmButton = { TextButton({ info = false }) { Text("OK") } },
        title = { Text(stringResource(R.string.caffeine, total, limit)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (total > limit) Text(stringResource(R.string.over))
            if (since > Calc.window(p) - 480) Text(stringResource(R.string.late))
            Text(stringResource(R.string.pair))
            Text(stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodySmall)
        } })
    if (espresso) {
        var dose by remember { mutableStateOf("18") }
        var volume by remember { mutableIntStateOf(30) }
        val d = dose.replace(',', '.').toFloatOrNull()?.takeIf { it in 1f..40f }
        AlertDialog({ espresso = false },
            confirmButton = { Button({ stream = Color(0xFFB07A4F); pour++; log("ESPRESSO", d, volume.toFloat(), Calc.espressoMg(d!!, p.mgPerG)); espresso = false },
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
    val locale = LocalConfiguration.current.locales[0]
    val stats by remember { Store.dao(c).stats() }.collectAsState(emptyList())
    val today = Calc.day(LocalDateTime.now(), p.wake)
    val byDate = stats.associateBy { LocalDate.parse(it.date) }
    val met = byDate.filterValues { it.done * 250 + it.ml >= it.target * 250 }.keys
    val days = (13L downTo 0L).map { today.minusDays(it) }
    var picked by remember { mutableStateOf(today) }
    fun part(d: LocalDate) = byDate[d]?.let { ((it.done * 250 + it.ml) / (it.target * 250f)).coerceIn(0f, 1f) } ?: 0f
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item { Text(stringResource(R.string.stats), style = MaterialTheme.typography.headlineMedium) }
        item {
            LazyRow(state = rememberLazyListState(13), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(days) { d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Orb(d.toString(), d == picked, onClick = { picked = d }) { Text("${d.dayOfMonth}") }
                        Text(d.format(DateTimeFormatter.ofPattern("EE", locale)), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        item {
            val x = byDate[picked]
            val target = (x?.target ?: p.target) * 250
            Panel {
                Text(stringResource(R.string.ml_of, (x?.done ?: 0) * 250 + (x?.ml ?: 0), target), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.caffeine, x?.mg ?: 0, Calc.ceilingMg(p.age, p.weight)))
            }
        }
        item {
            Panel {
                Text(stringResource(R.string.last14), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(140.dp), Arrangement.spacedBy(6.dp)) {
                    days.forEach { d ->
                        Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(Color(0x18FFFFFF)), Alignment.BottomCenter) {
                            if (part(d) > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(part(d)).clip(CircleShape)
                                .background(if (d == picked) Color.White else Violet.copy(alpha = 0.55f)))
                        }
                    }
                }
                Text(stringResource(R.string.streak, Calc.streak(met, today)), style = MaterialTheme.typography.titleMedium)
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
