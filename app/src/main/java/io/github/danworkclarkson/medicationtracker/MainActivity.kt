package io.github.danworkclarkson.medicationtracker

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DayState.sync(this)
        setContent { AppTheme { TrackerScreen(DoseStore.get(this)) } }
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val page = colorResource(R.color.page)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = colorResource(R.color.due_bg),
            onPrimary = colorResource(R.color.due_text),
            primaryContainer = colorResource(R.color.taken_bg),
            onPrimaryContainer = colorResource(R.color.taken_text),
            background = page,
            surface = page,
            onBackground = if (dark) Color(0xFFE3ECEE) else Color(0xFF13262A),
            onSurface = if (dark) Color(0xFFE3ECEE) else Color(0xFF13262A),
            onSurfaceVariant = if (dark) Color(0xFFA8B9BD) else Color(0xFF4A5F64),
        ),
        content = content
    )
}

/** Today's date, kept right if the screen is left open past midnight. */
@Composable
private fun rememberToday(): LocalDate {
    val context = LocalContext.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { today = LocalDate.now() }
        }
        // All system broadcasts; TIME_TICK arrives each minute while the screen is on.
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        onDispose { context.unregisterReceiver(receiver) }
    }
    return today
}

@Composable
private fun TrackerScreen(store: DoseStore) {
    val today = rememberToday()
    val revision by store.revision.collectAsState()
    val doses = remember(revision) { store.all().associateBy { it.day } }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            TodayPanel(today, doses[today], doses.values.lastOrNull()) { store.takeNow() }
            Spacer(Modifier.height(12.dp))
            ReminderRow()
            Spacer(Modifier.height(24.dp))
            Calendar(YearMonth.from(today).plusMonths(offset.toLong()), today, doses,
                canGoForward = offset < 0,
                onMove = { offset += it },
                onDay = { editing = it })
        }
    }

    editing?.let { day ->
        DayDialog(day, today, doses[day],
            onSave = { store.set(day, it); editing = null },
            onRemove = { store.remove(day); editing = null },
            onClose = { editing = null })
    }
}

@Composable
private fun TodayPanel(today: LocalDate, dose: Dose?, last: Dose?, onTake: () -> Unit) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(formatLong(today), color = muted, fontSize = 16.sp)
    Spacer(Modifier.height(4.dp))
    if (dose != null) {
        Text("Pill taken", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_mark_taken), null, Modifier.size(36.dp), tint = Color.Unspecified)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Taken at ${formatTime(context, dose.takenAt)}",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("Nothing more to take today", fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    } else {
        Text("Pill not taken yet", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Button(onTake, Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = RoundedCornerShape(24.dp)) {
            Text("I've taken my pill", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }
        last?.let {
            Spacer(Modifier.height(8.dp))
            Text("Last pill: ${formatShort(it.day)}, ${formatTime(context, it.takenAt)}", color = muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ReminderRow() {
    val context = LocalContext.current
    val reminder = remember { Reminder(context.applicationContext) }
    var enabled by remember { mutableStateOf(reminder.enabled) }
    var time by remember { mutableStateOf(reminder.time) }
    var allowed by remember { mutableStateOf(reminder.allowed()) }
    var choosing by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun apply(on: Boolean, at: LocalTime = time) {
        reminder.set(on, at)
        enabled = on; time = at; allowed = reminder.allowed()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { apply(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = reminder.allowed() }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Change reminder time") { choosing = true }
                .padding(vertical = 8.dp)
        ) {
            Text("Remind me at ${formatTime(context, time)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(if (enabled) "Only if the pill isn't recorded. Tap to change." else "Off. Tap to change the time.",
                fontSize = 14.sp, color = muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(enabled, { on ->
            if (on && !allowed && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else apply(on)
        }, Modifier.spokenAs("Daily reminder"))
    }
    if (enabled && !allowed) {
        Text("Notifications are blocked, so this reminder won't appear.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
        TextButton({
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Allow notifications") }
    }
    if (choosing) ReminderTimeDialog(time, onSave = { apply(enabled, it); choosing = false }) { choosing = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(time: LocalTime, onSave: (LocalTime) -> Unit, onClose: () -> Unit) {
    val picker = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Reminder time", fontSize = 20.sp) },
        text = { TimeInput(picker) },
        confirmButton = { TextButton({ onSave(LocalTime.of(picker.hour, picker.minute)) }) { Text("Save time") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } }
    )
}

private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
private fun Calendar(
    month: YearMonth, today: LocalDate, doses: Map<LocalDate, Dose>,
    canGoForward: Boolean, onMove: (Int) -> Unit, onDay: (LocalDate) -> Unit
) {
    val firstDay = doses.keys.firstOrNull()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(monthTitle.format(month), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
            val taken = days.count { it in doses }
            val missed = days.count { isMissed(it, today, firstDay, doses.keys) }
            Text("$taken taken, $missed missed", color = muted, fontSize = 14.sp)
        }
        TextButton({ onMove(-1) }, Modifier.spokenAs("Previous month")) { Text("‹", fontSize = 28.sp) }
        TextButton({ onMove(1) }, Modifier.spokenAs("Next month"), enabled = canGoForward) { Text("›", fontSize = 28.sp) }
    }
    Spacer(Modifier.height(12.dp))
    Row {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
            Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = muted)
        }
    }
    Spacer(Modifier.height(4.dp))
    monthWeeks(month).forEach { week ->
        Row {
            week.forEach { day ->
                Box(Modifier.weight(1f)) {
                    if (day != null) DayCell(day, today, doses[day],
                        isMissed(day, today, firstDay, doses.keys)) { onDay(day) }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("Tap a day to correct it.", color = muted, fontSize = 14.sp)
}

/** Replaces the spoken label of a control and its contents, keeping it clickable. */
private fun Modifier.spokenAs(label: String) = semantics(mergeDescendants = true) { contentDescription = label }

@Composable
private fun DayCell(day: LocalDate, today: LocalDate, dose: Dose?, missed: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val future = day > today
    val time = dose?.let { formatTime(context, it.takenAt) }
    val status = when {
        time != null -> "taken at $time"
        missed -> "missed"
        future -> "upcoming"
        else -> "not taken"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !future, onClick = onClick)
            .spokenAs("${formatLong(day)}, $status")
            .then(
                if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                else Modifier
            )
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "${day.dayOfMonth}", fontSize = 13.sp,
            fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
            color = if (future) muted.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
        )
        Box(Modifier.padding(vertical = 2.dp).size(26.dp), contentAlignment = Alignment.Center) {
            when {
                dose != null -> Icon(painterResource(R.drawable.ic_mark_taken), null, Modifier.fillMaxSize(), tint = Color.Unspecified)
                missed -> Box(Modifier.size(22.dp).border(1.5.dp, MaterialTheme.colorScheme.error, CircleShape))
            }
        }
        Text(time ?: "", fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, color = muted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(
    day: LocalDate, today: LocalDate, dose: Dose?,
    onSave: (OffsetDateTime) -> Unit, onRemove: () -> Unit, onClose: () -> Unit
) {
    val context = LocalContext.current
    val start = remember { dose?.takenAt?.toLocalTime() ?: LocalTime.now() }
    val picker = rememberTimePickerState(start.hour, start.minute, DateFormat.is24HourFormat(context))
    val chosen = LocalTime.of(picker.hour, picker.minute)
    val inFuture = day == today && chosen > LocalTime.now()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(formatLong(day), fontSize = 20.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (dose != null) "Recorded at ${formatTime(context, dose.takenAt)}. Change the time, or remove the tick if you didn't take it."
                    else "Nothing recorded. If you took your pill, set the time and save."
                )
                Spacer(Modifier.height(16.dp))
                TimeInput(picker)
                if (inFuture) Text("That time hasn't happened yet.", color = MaterialTheme.colorScheme.error)
                if (dose != null) TextButton(onRemove) {
                    Text("Remove tick", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton({ onSave(day.atTime(chosen).atZone(ZoneId.systemDefault()).toOffsetDateTime()) }, enabled = !inFuture) {
                Text(if (dose != null) "Save time" else "Mark as taken")
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } }
    )
}
