package app.cycleoffline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Content
import app.cycleoffline.data.Repository
import app.cycleoffline.health.BmiMath
import app.cycleoffline.health.GestationalAge
import app.cycleoffline.health.PregnancyMath
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun PregnancyHome(gestational: GestationalAge, dueDate: LocalDate, repo: Repository) {
    val scope = rememberCoroutineScope()
    val kicks by repo.kicks.collectAsState(initial = emptyList())
    val weights by repo.weights.collectAsState(initial = emptyList())
    val todos by repo.todos.collectAsState(initial = emptyList())
    val letters by repo.letters.collectAsState(initial = emptyList())
    val favNames by repo.babyNameFavs.collectAsState(initial = emptyList())
    var kickSessionId by remember { mutableStateOf<Long?>(null) }
    var weightInput by remember { mutableStateOf("") }
    var letterTitle by remember { mutableStateOf("") }
    var letterBody by remember { mutableStateOf("") }
    var todoInput by remember { mutableStateOf("") }
    val (baby, mom, tip) = Content.weekCard(gestational.weeks)
    val todayKicks = kicks.filter { it.dateEpochDay == LocalDate.now().toEpochDay() }.sumOf { it.count }

    Column {
        SectionCard("Week ${gestational.weeks} + ${gestational.days} days · Trimester ${gestational.trimester}") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CycleRing(
                    progress = gestational.totalDays / 280f,
                    centerTop = "${gestational.daysUntilDue}",
                    centerBottom = "days to due date",
                )
                Spacer(Modifier.size(18.dp))
                Column {
                    Text("Due ${dueDate.format(dateFmt)}", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Baby is about the size of ${PregnancyMath.sizeComparison(gestational.weeks)}.")
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Baby", fontWeight = FontWeight.SemiBold); Text(baby)
            Spacer(Modifier.height(8.dp))
            Text("You", fontWeight = FontWeight.SemiBold); Text(mom)
            Spacer(Modifier.height(8.dp))
            Text("This week", fontWeight = FontWeight.SemiBold); Text(tip)
        }
        SectionCard("Kick counter") {
            Text("Kicks logged today: $todayKicks")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    scope.launch {
                        val id = kickSessionId ?: repo.startKickSession(LocalDate.now()).also { kickSessionId = it }
                        repo.incrementKick(id)
                    }
                }) { Text("Count a kick") }
                OutlinedButton(onClick = { kickSessionId = null }) { Text("End session") }
            }
        }
        SectionCard("Weight tracker") {
            val bmi = BmiMath.bmi(60.0, 165.0)
            val band = BmiMath.expectedGainBandAtWeekKg(bmi, gestational.weeks)
            Text("Healthy gain by week ${gestational.weeks}: ${"%.1f".format(band.start)}–${"%.1f".format(band.endInclusive)} kg (BMI ${"%.1f".format(bmi)})")
            weights.takeLast(5).forEach {
                Text("• ${LocalDate.ofEpochDay(it.dateEpochDay).format(shortFmt)} — ${it.weightKg} kg")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(weightInput, { weightInput = it }, label = { Text("Weight (kg)") },
                    modifier = Modifier.weight(1f))
                Button(onClick = {
                    weightInput.toDoubleOrNull()?.let { kg ->
                        scope.launch { repo.saveWeight(LocalDate.now(), kg, gestational.weeks) }
                        weightInput = ""
                    }
                }) { Text("Log") }
            }
        }
        SectionCard("To-do list") {
            todos.forEach { todo ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(todo.done, { scope.launch { repo.setTodoDone(todo.id, it) } })
                    Column {
                        Text(todo.title)
                        Text(todo.category, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(todoInput, { todoInput = it }, label = { Text("Add your own") },
                    modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (todoInput.isNotBlank()) { scope.launch { repo.addTodo(todoInput.trim()) }; todoInput = "" }
                }) { Text("Add") }
            }
        }
        SectionCard("Baby names") {
            Text("Tap ♥ to keep a favourite. Original starter list — expand offline anytime.")
            Spacer(Modifier.height(8.dp))
            Content.babyNames.forEach { name ->
                val fav = favNames.any { it.name == name.name }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(name.name, fontWeight = FontWeight.SemiBold)
                        Text("${name.origin} · ${name.meaning}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { scope.launch { repo.toggleBabyName(name.name, name.origin, !fav) } }) {
                        Text(if (fav) "♥" else "♡")
                    }
                }
            }
        }
        SectionCard("Letters to my baby") {
            letters.forEach { letter ->
                Text(letter.title, fontWeight = FontWeight.SemiBold)
                Text(letter.body)
                TextButton(onClick = { scope.launch { repo.deleteLetter(letter.id) } }) { Text("Delete") }
            }
            OutlinedTextField(letterTitle, { letterTitle = it }, label = { Text("Title") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(letterBody, { letterBody = it }, label = { Text("Dear baby…") },
                modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                if (letterBody.isNotBlank()) {
                    scope.launch { repo.addLetter(letterTitle.ifBlank { "A letter" }, letterBody) }
                    letterTitle = ""; letterBody = ""
                }
            }) { Text("Save letter") }
        }
    }
}

@Composable
fun DiscoverScreen(repo: Repository, mode: Mode) {
    val scope = rememberCoroutineScope()
    val states by repo.articleState.collectAsState(initial = emptyList())
    var category by remember { mutableStateOf("All") }
    var expanded by remember { mutableStateOf<String?>(null) }
    val categories = listOf("All", "Saved") + Content.articles.map { it.category }.distinct()
    val visible = Content.articles.filter { article ->
        when (category) {
            "All" -> mode.key in article.modes
            "Saved" -> states.any { it.articleId == article.id && it.saved }
            else -> article.category == category
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("Discover", style = MaterialTheme.typography.headlineMedium)
            Text("Original articles, bundled in the app. No downloads, ever.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Column {
                categories.chunked(3).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                }
            }
        }
        items(visible) { article ->
            val state = states.firstOrNull { it.articleId == article.id }
            SectionCard(article.title) {
                Text("${article.category} · ${article.minutes} min read" +
                    if (state?.read == true) " · Read" else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                if (expanded == article.id) {
                    Spacer(Modifier.height(8.dp))
                    Text(article.body)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val opening = expanded != article.id
                        expanded = if (opening) article.id else null
                        if (opening) scope.launch {
                            repo.setArticleState(article.id, state?.saved == true, true)
                        }
                    }) { Text(if (expanded == article.id) "Close" else "Read") }
                    TextButton(onClick = {
                        scope.launch { repo.setArticleState(article.id, !(state?.saved == true), state?.read == true) }
                    }) { Text(if (state?.saved == true) "♥ Saved" else "♡ Save") }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun WellbeingScreen(repo: Repository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val liked by repo.affirmationState.collectAsState(initial = emptyList())
    val habits by repo.habits.collectAsState(initial = emptyList())
    val history by repo.habitHistory.collectAsState(initial = emptyList())
    var habitInput by remember { mutableStateOf("") }
    var breathing by remember { mutableStateOf(false) }
    var breathPhase by remember { mutableStateOf("Ready") }
    var breathCycle by remember { mutableStateOf(0) }
    val today = LocalDate.now().toEpochDay()

    LaunchedEffect(breathing) {
        if (!breathing) { breathPhase = "Ready"; return@LaunchedEffect }
        while (breathing) {
            breathPhase = "Breathe in…"; delay(4000)
            if (!breathing) break
            breathPhase = "Hold"; delay(4000)
            if (!breathing) break
            breathPhase = "Breathe out…"; delay(6000)
            breathCycle++
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back") }
                Text("Wellbeing", style = MaterialTheme.typography.headlineMedium)
            }
            SectionCard("Breath training") {
                Text(breathPhase, style = MaterialTheme.typography.headlineMedium)
                Text("Cycles completed: $breathCycle · 4s in, 4s hold, 6s out")
                Spacer(Modifier.height(10.dp))
                Button(onClick = { breathing = !breathing }) {
                    Text(if (breathing) "Stop" else "Start breathing")
                }
            }
            SectionCard("Habits today") {
                habits.forEach { habit ->
                    val done = history.any { it.taskId == habit.id && it.dateEpochDay == today }
                    val streak = history.count { it.taskId == habit.id }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(done, { scope.launch { repo.setHabitDone(habit.id, LocalDate.now(), it) } })
                        Column {
                            Text(habit.name)
                            Text("$streak completions logged", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(habitInput, { habitInput = it }, label = { Text("New habit") },
                        modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (habitInput.isNotBlank()) { scope.launch { repo.addHabit(habitInput.trim()) }; habitInput = "" }
                    }) { Text("Add") }
                }
            }
        }
        items(Content.affirmations) { affirmation ->
            val isLiked = liked.any { it.affirmationId == affirmation.id && it.liked }
            SectionCard(affirmation.category) {
                Text("“${affirmation.text}”", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { scope.launch { repo.setAffirmationLiked(affirmation.id, !isLiked) } }) {
                    Text(if (isLiked) "♥ Liked" else "♡ Like")
                }
            }
        }
        item {
            SectionCard("Pregnancy yoga") {
                Text("Gentle illustrated sequences ship with the content pack. " +
                    "Cat-cow, side stretch, supported squat and relaxation — always within comfort, " +
                    "and stop if anything hurts.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
