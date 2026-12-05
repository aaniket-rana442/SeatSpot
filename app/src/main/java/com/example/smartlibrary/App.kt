package com.example.smartlibrary
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.*

val Dark = Color(0xFF0B4F3A); val Green = Color(0xFF10B981); val Red = Color(0xFFEF4444); val Blue = Color(0xFF3B82F6)
val Grey = Color(0xFF9CA3AF); val Mint = Color(0xFFE8F8F1); val Ink = Color(0xFF111827)
val Scheme = lightColorScheme(primary = Dark, onPrimary = Color.White, secondary = Green, background = Color(0xFFF7F9FC),
    surface = Color.White, primaryContainer = Mint, onPrimaryContainer = Dark)
val StudentTabs: List<Pair<String, ImageVector>> = listOf("Seats" to Icons.Filled.Home, "Books" to Icons.Filled.List,
    "Facilities" to Icons.Filled.Build, "AI Assistant" to Icons.Filled.Star, "Activity" to Icons.Filled.DateRange)
val LibTabs: List<Pair<String, ImageVector>> = listOf("Overview" to Icons.Filled.Home, "Requests" to Icons.Filled.Check,
    "Books" to Icons.Filled.List, "Seats" to Icons.Filled.Place, "Chambers" to Icons.Filled.Build)
val ChNames = listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon")

fun fmt(t: Long) = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(t))
fun fmtT(t: Long) = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(t))
fun floorName(f: Int) = if (f == 0) "Ground" else "Floor $f"
fun floorTitle(f: Int) = when (f) { 0 -> "Ground Collaborative Area"; 2 -> "Floor 2 Reading Hall"; 4 -> "Floor 4 Study Hall"; else -> "Floor 5 Private Chambers" }
fun cname(c: Chamber) = "Chamber " + ChNames.getOrElse((c.id.removePrefix("c").toIntOrNull() ?: 1) - 1) { c.name }

// ---------- reusable pieces ----------
@Composable fun Panel(m: Modifier = Modifier, c: @Composable ColumnScope.() -> Unit) =
    Card(m.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)) { Column(Modifier.padding(14.dp), content = c) }
@Composable fun GBtn(t: String, enabled: Boolean = true, m: Modifier = Modifier, onClick: () -> Unit) =
    Button(onClick, m, enabled, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Dark)) { Text(t, fontSize = 13.sp) }
@Composable fun Pill(text: String, sel: Boolean, onClick: () -> Unit) =
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (sel) Dark else Color.White)
        .border(1.dp, if (sel) Dark else Color(0xFFD1D5DB), RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(text, fontSize = 13.sp, color = if (sel) Color.White else Ink) }
@Composable fun tfc() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Dark, focusedLabelColor = Dark, cursorColor = Dark)
@Composable fun Title(t: String) = Text(t, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)

@Composable fun Header(u: User, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().background(Dark).padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(Color.White.copy(alpha = .2f), CircleShape), contentAlignment = Alignment.Center) {
            Text(u.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Smart Library", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (u.lib) "LIBRARIAN" else "STUDENT", fontSize = 9.sp, color = Color.White,
                    modifier = Modifier.background(Color.White.copy(alpha = .2f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                Text("  ${u.id}", color = Color.White.copy(alpha = .85f), fontSize = 12.sp) } }
        IconButton({ Toast.makeText(ctx, "No new notifications", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Filled.Notifications, null, tint = Color.White) }
        IconButton(onLogout) { Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = Color.White) }
    }
}

@Composable fun Shell(u: User, tabs: List<Pair<String, ImageVector>>, onLogout: () -> Unit, content: @Composable (Int) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(topBar = { Header(u, onLogout) }, bottomBar = {
        NavigationBar(containerColor = Mint) { tabs.forEachIndexed { i, (t, ic) ->
            NavigationBarItem(tab == i, { tab = i }, { Icon(ic, null) }, label = { Text(t, fontSize = 10.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Dark, selectedTextColor = Dark, indicatorColor = Color(0xFFCDEFE0))) } }
    }) { p -> Box(Modifier.padding(p)) { content(tab) } }
}

// ---------- root / splash / login ----------
@Composable fun AppRoot() {
    var user by remember { mutableStateOf<User?>(null) }
    var splash by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Connecting...") }
    var tryN by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(2200); splash = false }
    LaunchedEffect(tryN) {
        status = "Connecting..."
        status = try { withTimeout(15000) { Repo.seed() }; "ready" }
        catch (e: Exception) { "Database error: ${e.message}" }
    }
    MaterialTheme(colorScheme = Scheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val u = user
            when { splash -> Splash()
                   u == null -> LoginScreen(status, { tryN++ }) { user = it }
                   u.lib -> Shell(u, LibTabs, { user = null }) { t -> when (t) { 0 -> LibOverview(); 1 -> LibRequests(); 2 -> LibBooks(); 3 -> SeatsTab(u); else -> Panel(Modifier.padding(16.dp)) { Text("Group Study Chambers (Floor 4)", fontWeight = FontWeight.Bold); ChambersSection(u, true) } } }
                   else -> Shell(u, StudentTabs, { user = null }) { t -> when (t) { 0 -> SeatsTab(u); 1 -> BooksTab(u); 2 -> FacilitiesTab(u); 3 -> AiTab(u); else -> ActivityTab(u) } } }
        }
    }
}

@Composable fun Splash() {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val a by animateFloatAsState(if (go) 1f else 0f, tween(900), label = "fade")
    Box(Modifier.fillMaxSize().background(Dark), contentAlignment = Alignment.Center) {
        Column(Modifier.alpha(a), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Text("📚", fontSize = 48.sp) }
            Text("SMART LIBRARY", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
            Text("Intelligent Campus Library Management", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
            LinearProgressIndicator(Modifier.padding(top = 28.dp).width(120.dp), color = Green, trackColor = Color.White.copy(alpha = .2f))
        }
    }
}

@Composable fun LoginScreen(status: String, retry: () -> Unit, onLogin: (User) -> Unit) {
    var id by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }; var lib by remember { mutableStateOf(false) }
    var reg by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    val ready = status == "ready"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(48.dp))
        Box(Modifier.size(72.dp).background(Dark, CircleShape), contentAlignment = Alignment.Center) { Text("📚", fontSize = 32.sp) }
        Text("SMART LIBRARY", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Dark, modifier = Modifier.padding(top = 12.dp))
        Text("Intelligent Campus Library Management System", fontSize = 11.sp, color = Grey)
        Spacer(Modifier.height(24.dp))
        Panel { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (reg) "Create Student Account" else if (lib) "Librarian Sign In" else "Sign In to Your Account", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(id, { id = it.trim() }, label = { Text(if (lib) "Librarian ID" else "Student ID") }, leadingIcon = { Icon(Icons.Filled.Person, null, tint = Dark) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), colors = tfc())
            if (reg) OutlinedTextField(name, { name = it }, label = { Text("Full name") }, leadingIcon = { Icon(Icons.Filled.Face, null, tint = Dark) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), colors = tfc())
            OutlinedTextField(pw, { pw = it }, label = { Text("Password") }, leadingIcon = { Icon(Icons.Filled.Lock, null, tint = Dark) },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), colors = tfc())
            GBtn(if (reg) "Register & Continue" else "Log In", ready, Modifier.fillMaxWidth().height(50.dp)) {
                scope.launch {
                    try {
                        if (reg) {
                            if (id.isEmpty() || pw.isEmpty() || name.isEmpty()) { Toast.makeText(ctx, "Fill all fields", Toast.LENGTH_SHORT).show(); return@launch }
                            val e = Repo.register(id, name, pw)
                            if (e != null) Toast.makeText(ctx, e, Toast.LENGTH_SHORT).show() else onLogin(User(id, name, false))
                        } else {
                            val u = Repo.login(id, pw, lib)
                            if (u != null) onLogin(u) else Toast.makeText(ctx, "Wrong ID or password", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) { Toast.makeText(ctx, "Error: ${e.message}", Toast.LENGTH_LONG).show() }
                }
            }
            if (!lib) TextButton({ reg = !reg }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (reg) "Already registered? Log in" else "New student? Create account", color = Dark, fontWeight = FontWeight.SemiBold) }
            TextButton({ lib = !lib; reg = false }, Modifier.align(Alignment.CenterHorizontally)) { Text(if (lib) "Back to student login" else "Librarian login", color = Grey, fontSize = 12.sp) }
        } }
        if (status.startsWith("Database")) Panel(Modifier.padding(top = 12.dp)) { Text(status, color = Red, fontSize = 12.sp); TextButton(retry) { Text("Retry") } }
        else if (!ready) LinearProgressIndicator(Modifier.padding(top = 16.dp).fillMaxWidth(), color = Dark)
    }
}

// ---------- seats (student + librarian) ----------
@Composable fun SeatChip(s: Seat, c: Color, onTap: () -> Unit) =
    Box(Modifier.size(46.dp, 42.dp).background(c, RoundedCornerShape(10.dp)).clickable(onClick = onTap), contentAlignment = Alignment.Center) {
        Text("%03d".format(s.number), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }

@Composable fun TableCard(b: List<Seat>, floor: Int, color: (Seat) -> Color, tap: (Seat) -> Unit) = Panel {
    if (floor == 5) {
        Text("Chambers ${b.first().number}–${b.last().number}", fontWeight = FontWeight.Bold)
        b.chunked(5).forEach { row -> Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) { row.forEach { SeatChip(it, color(it)) { tap(it) } } } }
    } else {
        val n = (b.first().number - 1) / 8 + 1
        Row(Modifier.fillMaxWidth()) {
            Text(if (floor == 0) "Discussion Table $n" else "Study Table $n", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("${b.count { color(it) == Green }}/${b.size} Available", color = Green, fontSize = 12.sp) }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceEvenly) { b.take(4).forEach { SeatChip(it, color(it)) { tap(it) } } }
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).background(Color(0xFF7B4A1E), RoundedCornerShape(6.dp)).padding(6.dp), contentAlignment = Alignment.Center) {
            Text("WOODEN STUDY TABLE $n", color = Color(0xFFF5DEB3), fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { b.drop(4).forEach { SeatChip(it, color(it)) { tap(it) } } }
    }
}

@Composable fun SeatsTab(u: User) {
    val seats by Repo.allSeats().collectAsState(emptyList())
    var floor by remember { mutableIntStateOf(2) }; var range by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf<Seat?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(20000); now = System.currentTimeMillis() } }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    fun color(s: Seat) = when (s.eff(now)) { "booked" -> if (s.bookedBy == u.id) Blue else Red; "maintenance" -> Grey; else -> Green }
    val onFloor = seats.filter { it.floor == floor }.sortedBy { it.number }
    val free = onFloor.count { it.eff(now) == "available" }; val occ = onFloor.count { it.eff(now) == "booked" }
    val shown = if (range == 0) onFloor else onFloor.filter { (it.number - 1) / 50 == range - 1 }
    val blocks = shown.chunked(if (floor == 5) 20 else 8)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title(if (u.lib) "Seat Monitor" else "Library Floors & Seating") }
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 2, 3, 4, 5).forEach { f -> Pill(if (f == 0) "Ground" else "Floor $f", floor == f) { floor = f; range = 0 } } } }
        if (floor == 3) item { Panel { Text("Floor 3 – iMac & Computer Lab", fontWeight = FontWeight.Bold)
            Text("No seat booking here. Students request workstation access (Facilities tab) and the librarian approves it.", fontSize = 12.sp, color = Grey) } }
        else {
            item { Column { Text("${floorTitle(floor)} (${onFloor.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row { Text("$free available", color = Green, fontSize = 12.sp); Text(" / $occ occupied", color = Red, fontSize = 12.sp) } } }
            if (onFloor.size > 50) item {
                val n = (onFloor.size + 49) / 50
                val labels = listOf("All (${onFloor.size})") + (1..n).map { "${(it - 1) * 50 + 1}–${minOf(it * 50, onFloor.size)}" }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { labels.forEachIndexed { i, l -> Pill(l, range == i) { range = i } } } }
            item { Row(Modifier.fillMaxWidth().background(Color(0xFFEEF2F5), RoundedCornerShape(12.dp)).padding(10.dp), Arrangement.SpaceEvenly) {
                listOf("Available" to Green, "Occupied" to Red, "Yours" to Blue, "Maintenance" to Grey).forEach { (t, c) ->
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).background(c, CircleShape)); Text(" $t", fontSize = 10.sp) } } } }
            items(blocks.size) { i -> TableCard(blocks[i], floor, ::color) { sel = it } }
        }
    }
    sel?.let { s ->
        val st = s.eff(now)
        AlertDialog(onDismissRequest = { sel = null }, title = { Text(if (u.lib) "Manage seat" else "Confirm Seat Reservation", fontWeight = FontWeight.Bold) },
            text = { Column { Text("${floorName(s.floor)} • Seat S%03d".format(s.number), color = Dark, fontWeight = FontWeight.SemiBold)
                Text(when {
                    u.lib -> "Status: $st"
                    st == "available" -> if (s.floor == 5) "Reserved for 60 minutes. One booking per day." else "This seat is reserved under your name until you release it when leaving."
                    s.bookedBy == u.id -> "This is your seat."
                    st == "booked" -> "Already booked by another student." else -> "Under maintenance." }, fontSize = 12.sp, color = Grey) } },
            confirmButton = {
                if (u.lib) GBtn(if (st == "available") "Mark maintenance" else "Make available") { scope.launch { Repo.setSeat(s.id, if (st == "available") "maintenance" else "available"); sel = null } }
                else if (st == "available") GBtn("Reserve Now") { scope.launch {
                    val e = Repo.bookSeat(s, u.id)
                    if (e != null) Toast.makeText(ctx, e, Toast.LENGTH_LONG).show() else Repo.log(u.id, "Reserved ${floorName(s.floor)} seat ${s.number}")
                    sel = null } }
                else if (s.bookedBy == u.id) GBtn("Release") { scope.launch { Repo.setSeat(s.id, "available"); Repo.log(u.id, "Released ${floorName(s.floor)} seat ${s.number}"); sel = null } } },
            dismissButton = { OutlinedButton({ sel = null }, shape = RoundedCornerShape(12.dp)) { Text("Cancel", color = Dark) } })
    }
}

// ---------- books ----------
@Composable fun BooksTab(u: User) {
    val books by Repo.books().collectAsState(emptyList()); val reqs by Repo.requests().collectAsState(emptyList())
    var q by remember { mutableStateOf("") }; var cat by remember { mutableStateOf("All") }
    var ask by remember { mutableStateOf(false) }; var nt by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    val shown = books.filter { (cat == "All" || it.category == cat) && listOf(it.title, it.author, it.isbn, it.category).any { f -> f.contains(q, true) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { OutlinedTextField(q, { q = it }, placeholder = { Text("Search by title, author, ISBN...") }, leadingIcon = { Icon(Icons.Filled.Search, null) },
            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), colors = tfc()) }
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("All") + books.map { it.category }.distinct().sorted()).forEach { c -> Pill(c, cat == c) { cat = c } } } }
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${shown.size} Books Listed", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton({ ask = true }) { Text("+ Suggest Book Purchase", color = Dark, fontSize = 12.sp) } } }
        items(shown) { b ->
            val my = reqs.filter { it.studentId == u.id && it.ref == b.id && it.type == "ISSUE" }.maxByOrNull { it.time }?.status
            Panel { Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(Dark, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("📖", fontSize = 24.sp) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(b.title, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text("by ${b.author}", fontSize = 12.sp, color = Grey)
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(b.category, fontSize = 10.sp, color = Dark, modifier = Modifier.background(Mint, RoundedCornerShape(6.dp)).padding(6.dp, 2.dp))
                        Text("  ${b.quantity} available", fontSize = 10.sp, color = if (b.quantity > 0) Green else Red) } }
                if (my == "PENDING") GBtn("Pending", false) {}
                else if (b.quantity > 0) GBtn("Issue") { scope.launch { Repo.addReq("ISSUE", u.id, b.title, b.id); Toast.makeText(ctx, "Issue request sent", Toast.LENGTH_SHORT).show() } }
                else OutlinedButton({ scope.launch { Repo.addReq("PURCHASE", u.id, b.title); Toast.makeText(ctx, "Purchase request sent", Toast.LENGTH_SHORT).show() } }, shape = RoundedCornerShape(12.dp)) { Text("Request", color = Dark, fontSize = 13.sp) }
            } }
        }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("Suggest a book purchase") },
        text = { OutlinedTextField(nt, { nt = it }, label = { Text("Book title / author") }, colors = tfc()) },
        confirmButton = { GBtn("Send") { scope.launch { if (nt.isNotBlank()) Repo.addReq("PURCHASE", u.id, nt); nt = ""; ask = false } } },
        dismissButton = { TextButton({ ask = false }) { Text("Cancel", color = Dark) } })
}

// ---------- facilities ----------
@Composable fun ChambersSection(u: User, lib: Boolean) {
    val chambers by Repo.chambers().collectAsState(emptyList())
    var sel by remember { mutableStateOf<Chamber?>(null) }
    var team by remember { mutableStateOf("") }; var purpose by remember { mutableStateOf("") }; var size by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    chambers.sortedBy { it.id }.forEach { c ->
        val free = c.bookedBy.isEmpty()
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).background(Mint, RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(cname(c), fontWeight = FontWeight.Bold, color = Dark)
                Text(if (free) "Cap: 10 Students • Floor 4" else "Booked: ${c.team} (${c.size}) by ${c.bookedBy}", fontSize = 11.sp, color = if (free) Grey else Red)
                if (free) Text("Acoustic Glass • Smart Display • Whiteboard", fontSize = 10.sp, color = Grey) }
            if (free && !lib) GBtn("Book") { team = ""; purpose = ""; size = ""; sel = c }
            else if (!free && (lib || c.bookedBy == u.id)) OutlinedButton({ scope.launch { Repo.releaseChamber(c.id); if (!lib) Repo.log(u.id, "Released ${cname(c)}") } }, shape = RoundedCornerShape(12.dp)) { Text(if (lib) "Cancel" else "Release", color = Dark) }
        }
    }
    sel?.let { c ->
        AlertDialog(onDismissRequest = { sel = null }, title = { Text("Book ${cname(c)}") },
            text = { Column {
                OutlinedTextField(team, { team = it }, label = { Text("Team name") }, colors = tfc())
                OutlinedTextField(size, { size = it.filter(Char::isDigit) }, label = { Text("Members (max 10)") }, colors = tfc())
                OutlinedTextField(purpose, { purpose = it }, label = { Text("Purpose") }, colors = tfc()) } },
            confirmButton = { GBtn("Confirm") { scope.launch {
                val n = size.toLongOrNull() ?: 0
                if (team.isEmpty() || n !in 1..10) Toast.makeText(ctx, "Enter team name and 1–10 members", Toast.LENGTH_SHORT).show()
                else { val e = Repo.bookChamber(c.id, u.id, team, purpose, n)
                    if (e != null) Toast.makeText(ctx, e, Toast.LENGTH_SHORT).show() else Repo.log(u.id, "Booked ${cname(c)} for team $team"); sel = null } } } },
            dismissButton = { TextButton({ sel = null }) { Text("Cancel", color = Dark) } })
    }
}

@Composable fun FacilitiesTab(u: User) {
    val reqs by Repo.requests().collectAsState(emptyList())
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Panel {
            Text("🖥  Floor 3 – iMac & Computer Lab", fontWeight = FontWeight.Bold)
            Text("20 high-spec iMac workstations. Access needs librarian approval.", fontSize = 12.sp, color = Grey)
            (1..20).forEach { n ->
                val d = "iMac Workstation $n"
                val st = reqs.filter { it.studentId == u.id && it.type == "IMAC" && it.detail == d }.maxByOrNull { it.time }?.status
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).background(Mint, RoundedCornerShape(12.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(d, fontWeight = FontWeight.Bold, color = Dark, fontSize = 14.sp); Text("Floor 3", fontSize = 11.sp, color = Green) }
                    GBtn(when (st) { "PENDING" -> "Pending"; "APPROVED" -> "Approved ✓"; "REJECTED" -> "Request Again"; else -> "Request Access" }, st == null || st == "REJECTED") {
                        scope.launch { Repo.addReq("IMAC", u.id, d); Toast.makeText(ctx, "Request sent", Toast.LENGTH_SHORT).show() } } } } } }
        item { Panel {
            Text("👥  Floor 4 – Group Study Chambers", fontWeight = FontWeight.Bold)
            Text("5 enclosed chambers for group discussions (up to 10 students).", fontSize = 12.sp, color = Grey)
            ChambersSection(u, false) } }
    }
}

// ---------- AI assistant (answers from live Firestore data) ----------
fun answer(q: String, u: User, seats: List<Seat>, books: List<Book>, ch: List<Chamber>, reqs: List<Req>): String {
    val t = q.lowercase(); val now = System.currentTimeMillis()
    fun free(f: Int) = seats.filter { it.floor == f && it.eff(now) == "available" }.sortedBy { it.number }
    fun nums(l: List<Seat>) = l.take(6).joinToString(", ") { "#" + it.number }
    val floor = when { "ground" in t -> 0; "second" in t -> 2; "third" in t -> 3; "fourth" in t -> 4; "fifth" in t -> 5
        else -> Regex("(?:floor|level)\\s*(\\d)").find(t)?.groupValues?.get(1)?.toIntOrNull() }
    val mine = reqs.filter { it.studentId == u.id }
    return when {
        "issued" in t || "due" in t || "return" in t || "my book" in t -> {
            val l = mine.filter { it.type == "ISSUE" && it.status == "APPROVED" }
            if (l.isEmpty()) "You have no issued books right now. Pending issue requests: ${mine.count { it.type == "ISSUE" && it.status == "PENDING" }}."
            else "Your issued books:\n" + l.joinToString("\n") { "• ${it.detail} – due ${fmt(it.due)}" } }
        "my seat" in t || "my booking" in t -> {
            val s = seats.firstOrNull { it.bookedBy == u.id && it.eff(now) == "booked" }
            if (s == null) "You have no active seat. Open the Seats tab to reserve one." else "You hold ${floorName(s.floor)}, seat ${s.number}. Release it from the Activity tab when you leave." }
        "private" in t || "60 min" in t || ("quiet" in t && floor == null) -> {
            val f = free(5); if (f.isEmpty()) "No private chambers are free right now." else "${f.size} private chambers are free on Floor 5, e.g. ${nums(f)}. Each booking lasts 60 minutes, one per day." }
        "group" in t || "cubicle" in t || "team" in t || "chamber" in t -> {
            val n = Regex("\\d+").find(t)?.value?.toIntOrNull(); val fc = ch.filter { it.bookedBy.isEmpty() }
            if (n != null && n > 10) "A group chamber holds at most 10 people."
            else if (fc.isEmpty()) "All 5 group chambers are booked right now."
            else "${fc.size} group chamber(s) free on Floor 4${if (n != null) " for $n people" else ""}: ${fc.sortedBy { it.id }.joinToString { cname(it) }}. Book from the Facilities tab." }
        "imac" in t || "computer" in t -> "To use the iMac lab (Floor 3): open Facilities, pick a workstation and tap Request Access. After the librarian approves, it shows Approved."
        listOf("recommend", "books", "author", "topic", "subject", "suggest", "isbn").any { it in t } -> {
            val stop = setOf("recommend", "books", "book", "for", "some", "the", "about", "suggest", "find", "show", "topic", "subject", "and", "with", "any", "good")
            val kw = Regex("[a-z]+").findAll(t).map { it.value }.filter { it.length > 2 && it !in stop }.toList()
            val m = books.filter { b -> kw.any { k -> (b.title + b.author + b.category).lowercase().contains(k) } }
            val res = if (m.isNotEmpty()) m else books.filter { it.quantity > 0 }
            (if (m.isNotEmpty()) "Matching books:\n" else "No exact match. Available books:\n") + res.take(4).joinToString("\n") { "• ${it.title} – ${it.author} (${it.quantity} copies)" } }
        floor == 3 -> "Floor 3 is the iMac lab – request a workstation in the Facilities tab."
        floor != null || "seat" in t || "available" in t || "free" in t ->
            if (floor != null) { val f = free(floor); "${floorName(floor)} has ${f.size} free seats" + (if (f.isNotEmpty()) ", e.g. ${nums(f)}." else ".") }
            else listOf(0, 2, 4, 5).joinToString("\n") { "${floorName(it)}: ${free(it).size} free seats" }
        else -> "I can check seats, group chambers, books, your issued books and iMac access. Try one of the suggestions above."
    }
}

@Composable fun AiTab(u: User) {
    val seats by Repo.allSeats().collectAsState(emptyList()); val books by Repo.books().collectAsState(emptyList())
    val ch by Repo.chambers().collectAsState(emptyList()); val reqs by Repo.requests().collectAsState(emptyList())
    val msgs = remember { mutableStateListOf(false to "Hello ${u.name}! I'm your Smart Library assistant. Ask me to find seats, recommend books, or guide you through library facilities.") }
    var input by remember { mutableStateOf("") }
    val ls = rememberLazyListState()
    fun send(t: String) { if (t.isBlank()) return; msgs.add(true to t); msgs.add(false to answer(t, u, seats, books, ch, reqs)); input = "" }
    LaunchedEffect(msgs.size) { ls.animateScrollToItem(msgs.size - 1) }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().background(Dark).padding(14.dp, 4.dp, 14.dp, 14.dp)) { Column {
            Text("✨ AI Library Assistant", color = Color.White, fontWeight = FontWeight.Bold); Text("Live database-powered answers", color = Color.White.copy(alpha = .8f), fontSize = 11.sp) } }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Find quiet seat on Floor 2", "Recommend books for programming", "Group chamber for 5", "My issued books", "How to book iMac?").forEach { Pill(it, false) { send(it) } } }
        LazyColumn(Modifier.weight(1f), state = ls, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(msgs.size) { i -> val (me, txt) = msgs[i]
                Box(Modifier.fillMaxWidth(), contentAlignment = if (me) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(txt, color = if (me) Color.White else Ink, fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth(.82f).background(if (me) Dark else Color(0xFFEEF2F5), RoundedCornerShape(16.dp)).padding(12.dp)) } } }
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Ask about seats, books, chambers...") }, singleLine = true, shape = RoundedCornerShape(24.dp), colors = tfc())
            IconButton({ send(input) }, Modifier.padding(start = 8.dp).background(Dark, CircleShape)) { Icon(Icons.AutoMirrored.Filled.Send, null, tint = Color.White) } }
    }
}

// ---------- activity ----------
@Composable fun ReqCard(r: Req, lib: Boolean, actions: (@Composable RowScope.() -> Unit)? = null) {
    val sc = when (r.status) { "APPROVED" -> Green; "REJECTED" -> Red; else -> Color(0xFFF59E0B) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${r.type} • ${r.detail}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text((if (lib) "${r.studentId} • " else "") + fmt(r.time) + (if (r.due > 0) " • Due ${fmt(r.due)}" else ""), fontSize = 11.sp, color = Grey) }
            Text(r.status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = sc, modifier = Modifier.background(sc.copy(alpha = .12f), RoundedCornerShape(50)).padding(8.dp, 4.dp)) }
        if (actions != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable fun ActivityTab(u: User) {
    val seats by Repo.allSeats().collectAsState(emptyList()); val reqs by Repo.requests().collectAsState(emptyList()); val acts by Repo.activity().collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val mine = seats.firstOrNull { it.bookedBy == u.id && it.eff(System.currentTimeMillis()) == "booked" }
    val myReqs = reqs.filter { it.studentId == u.id }.sortedByDescending { it.time }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title("My Activity & Exit Options") }
        item { Panel {
            if (mine == null) { Text("No Active Seat Reserved", fontWeight = FontWeight.Bold); Text("Browse the Seats tab to select your study seat.", fontSize = 12.sp, color = Grey) }
            else { Text("Active Seat: ${floorName(mine.floor)} • Seat ${mine.number}", fontWeight = FontWeight.Bold, color = Blue)
                Text(if (mine.expiresAt > 0) "Auto-releases at ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(mine.expiresAt))}" else "Release it when you leave the library so others can use it.", fontSize = 12.sp, color = Grey)
                GBtn("I'm Leaving – Release Seat", true, Modifier.padding(top = 8.dp)) { scope.launch { Repo.setSeat(mine.id, "available"); Repo.log(u.id, "Released ${floorName(mine.floor)} seat ${mine.number}") } } } } }
        item { Text("My Submitted Requests", fontWeight = FontWeight.Bold) }
        if (myReqs.isEmpty()) item { Text("No requests submitted yet.", color = Grey, fontSize = 13.sp) }
        items(myReqs) { ReqCard(it, false) }
        item { Text("Recent Activity History", fontWeight = FontWeight.Bold) }
        val h = acts.filter { it.studentId == u.id }.sortedByDescending { it.time }.take(20)
        if (h.isEmpty()) item { Text("No activity logged yet.", color = Grey, fontSize = 13.sp) }
        items(h) { Panel { Text(it.text, fontSize = 13.sp); Text(fmtT(it.time), fontSize = 11.sp, color = Grey) } }
    }
}

// ---------- librarian ----------
@Composable fun StatCard(m: Modifier, label: String, value: String) = Panel(m) { Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Dark); Text(label, fontSize = 12.sp, color = Grey) }

@Composable fun LibOverview() {
    val seats by Repo.allSeats().collectAsState(emptyList()); val books by Repo.books().collectAsState(emptyList())
    val reqs by Repo.requests().collectAsState(emptyList()); val ch by Repo.chambers().collectAsState(emptyList())
    val now = System.currentTimeMillis()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title("Library Overview") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { StatCard(Modifier.weight(1f), "Total seats", "${seats.size}"); StatCard(Modifier.weight(1f), "Occupied now", "${seats.count { it.eff(now) == "booked" }}") } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { StatCard(Modifier.weight(1f), "Pending requests", "${reqs.count { it.status == "PENDING" }}"); StatCard(Modifier.weight(1f), "Book copies", "${books.sumOf { it.quantity }}") } }
        item { Panel { Text("Occupancy by floor", fontWeight = FontWeight.Bold)
            listOf(0, 2, 4, 5).forEach { f -> val s = seats.filter { it.floor == f }; val o = s.count { it.eff(now) == "booked" }
                Text("${floorName(f)}: $o / ${s.size}", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                LinearProgressIndicator(progress = { if (s.isEmpty()) 0f else o / s.size.toFloat() }, Modifier.fillMaxWidth(), color = Dark, trackColor = Mint) }
            Text("Group chambers booked: ${ch.count { it.bookedBy.isNotEmpty() }} / ${ch.size}", fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) } }
    }
}

@Composable fun LibRequests() {
    val reqs by Repo.requests().collectAsState(emptyList())
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Title("Student Requests") }
        items(reqs.sortedWith(compareBy<Req> { it.status != "PENDING" }.thenByDescending { it.time })) { r ->
            ReqCard(r, true) { if (r.status == "PENDING") {
                GBtn("Approve") { scope.launch { Repo.decide(r, true)?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } } }
                OutlinedButton({ scope.launch { Repo.decide(r, false) } }, shape = RoundedCornerShape(12.dp)) { Text("Reject", color = Dark) } } } }
    }
}

@Composable fun LibBooks() {
    val books by Repo.books().collectAsState(emptyList())
    var add by remember { mutableStateOf(false) }
    var t by remember { mutableStateOf("") }; var a by remember { mutableStateOf("") }; var i by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }; var n by remember { mutableStateOf("1") }
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Title("Book Inventory") }; GBtn("+ Add Book") { add = true } } }
        items(books.sortedBy { it.title }) { b -> Panel { Text(b.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("${b.author} • ${b.category} • ISBN ${b.isbn}", fontSize = 11.sp, color = Grey)
            Text("${b.quantity} copies", fontSize = 12.sp, color = if (b.quantity > 0) Green else Red) } }
    }
    if (add) AlertDialog(onDismissRequest = { add = false }, title = { Text("New book") },
        text = { Column {
            OutlinedTextField(t, { t = it }, label = { Text("Title") }, colors = tfc()); OutlinedTextField(a, { a = it }, label = { Text("Author") }, colors = tfc())
            OutlinedTextField(i, { i = it }, label = { Text("ISBN") }, colors = tfc()); OutlinedTextField(c, { c = it }, label = { Text("Category") }, colors = tfc())
            OutlinedTextField(n, { n = it.filter(Char::isDigit) }, label = { Text("Copies") }, colors = tfc()) } },
        confirmButton = { GBtn("Save") { scope.launch { if (t.isNotBlank()) Repo.addBook(Book("", t, a, i, c, n.toLongOrNull() ?: 1)); t = ""; a = ""; i = ""; c = ""; add = false } } },
        dismissButton = { TextButton({ add = false }) { Text("Cancel", color = Dark) } })
}
