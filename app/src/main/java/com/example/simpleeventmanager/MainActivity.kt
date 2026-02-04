// MainActivity.kt
package com.example.simpleeventmanager

import android.Manifest
import android.R
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kizitonwose.calendar.compose.CalendarState
import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.kizitonwose.calendar.core.atStartOfMonth
import com.kizitonwose.calendar.core.firstDayOfWeekFromLocale
import com.example.simpleeventmanager.ui.theme.SimpleEventManagerTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import java.util.Calendar
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch // Import for coroutine scope


// BroadcastReceiver for handling notifications
class EventNotificationReceiver : BroadcastReceiver() {
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getStringExtra("EVENT_ID") ?: return
        val eventTitle = intent.getStringExtra("EVENT_TITLE") ?: "Event Reminder"
        val eventDescription = intent.getStringExtra("EVENT_DESCRIPTION") ?: "You have an upcoming event."

        val notificationManager = NotificationManagerCompat.from(context)


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
            }
            notificationManager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dialog_info) // A simple default icon
            .setContentTitle(eventTitle)
            .setContentText(eventDescription)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true) // Dismiss notification when tapped

        // Use a unique notification ID for each event
        // Using eventId.hashCode() as a simple unique ID
        notificationManager.notify(eventId.hashCode(), builder.build())
    }

    companion object {
        const val CHANNEL_ID = "event_manager_channel"
        const val CHANNEL_NAME = "Event Reminders"
        const val CHANNEL_DESCRIPTION = "Notifications for your scheduled events."
    }
}

class MainActivity : ComponentActivity() {

    // Lazily initialize the database and DAO
    private val database by lazy { AppDatabase.getDatabase(applicationContext) }
    private val eventDao by lazy { database.eventDao() }

    // Request launcher for POST_NOTIFICATIONS permission (Android 13+)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Toast.makeText(this, "Notification permission granted!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Notification permission denied. Cannot show reminders.", Toast.LENGTH_LONG).show()
        }
    }

    // Request launcher for SCHEDULE_EXACT_ALARM permission (Android 12+)
    private val requestExactAlarmPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "Exact alarm permission granted!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Exact alarm permission denied. Reminders might be delayed.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Request SCHEDULE_EXACT_ALARM permission on Android 12+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                requestExactAlarmPermissionLauncher.launch(intent)
            }
        }

        // Create notification channel on app start (for Android O and above)
        createNotificationChannel()

        setContent {
            SimpleEventManagerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Pass the DAO to the Composable screen
                    EventManagerScreen(eventDao = eventDao)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = EventNotificationReceiver.CHANNEL_NAME
            val descriptionText = EventNotificationReceiver.CHANNEL_DESCRIPTION
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(EventNotificationReceiver.CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventManagerScreen(eventDao: EventDao) { // Now accepts EventDao
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope() // Coroutine scope for database operations

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    // Collect all events from the database as a Flow
    val allEvents by eventDao.getAllEvents().collectAsState(initial = emptyList())

    // Transform the list of EventEntity to a map of LocalDate to List<Event> for UI display
    val eventsMap: Map<LocalDate, List<Event>> = remember(allEvents) {
        Log.d("EventManagerScreen", "Recalculating eventsMap. allEvents size: ${allEvents.size}")
        allEvents
            .map { it.toEvent() } // Convert EventEntity to Event
            .groupBy { it.date } // Group by LocalDate
            .mapValues { entry -> entry.value.sortedBy { it.time } } // Sort events for each date by time
    }

    var showAddEventDialog by remember { mutableStateOf(false) }

    val currentMonth = remember { YearMonth.now() }
    val startMonth = remember { currentMonth.minusMonths(100) }
    val endMonth = remember { currentMonth.plusMonths(100) }
    val firstDayOfWeek = remember { firstDayOfWeekFromLocale() }

    val calendarState = rememberCalendarState(
        startMonth = startMonth,
        endMonth = endMonth,
        firstVisibleMonth = currentMonth,
        firstDayOfWeek = firstDayOfWeek
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Event Manager") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddEventDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, "Add new event")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            HorizontalCalendar(
                modifier = Modifier.wrapContentHeight(),
                state = calendarState,
                dayContent = { day ->
                    Day(day, selectedDate, eventsMap[day.date]) { clickedDate ->
                        selectedDate = clickedDate
                    }
                },
                monthHeader = { month ->
                    MonthHeader(month.yearMonth)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Events on ${DateTimeFormatter.ofPattern("MMM dd,yyyy").format(selectedDate)}",
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            val eventsForSelectedDate = eventsMap[selectedDate] ?: emptyList() // Use eventsMap
            if (eventsForSelectedDate.isEmpty()) {
                Text(
                    text = "No events for this date.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    items(eventsForSelectedDate, key = { it.id }) { event ->
                        EventItem(event) { eventToDelete ->
                            Log.d("DeleteDebug", "Attempting to delete event with ID: ${eventToDelete.id}, Title: ${eventToDelete.title}")
                            coroutineScope.launch {
                                try {
                                    // *** CHANGED: Use deleteEventById instead of deleteEvent ***
                                    eventDao.deleteEventById(eventToDelete.id)
                                    cancelNotification(context, eventToDelete)
                                    Log.d("DeleteDebug", "Successfully deleted event with ID: ${eventToDelete.id}")
                                    Toast.makeText(context, "Event '${eventToDelete.title}' deleted.", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Log.e("DeleteDebug", "Error deleting event with ID: ${eventToDelete.id}", e)
                                    Toast.makeText(context, "Error deleting event: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddEventDialog) {
            AddEventDialog(
                onDismiss = { showAddEventDialog = false },
                onEventAdded = { newEvent ->
                    coroutineScope.launch {
                        val newEntityId = eventDao.insertEvent(newEvent.toEntity()) // Insert into DB
                        // If you need the ID for notification, update the newEvent with the generated ID
                        val eventWithId = newEvent.copy(id = newEntityId)
                        if (eventWithId.time != null) {
                            scheduleNotification(context, eventWithId)
                        }
                    }
                    showAddEventDialog = false
                },
                initialDate = selectedDate
            )
        }
    }
}

@Composable
fun Day(
    day: CalendarDay,
    selectedDate: LocalDate,
    eventsForDay: List<Event>?, // Now takes List<Event>
    onClick: (LocalDate) -> Unit
) {
    val isSelected = selectedDate == day.date
    val hasEvents = !eventsForDay.isNullOrEmpty()

    Column(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(4.dp)
            .background(
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(enabled = day.position == DayPosition.MonthDate) { onClick(day.date) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = day.date.dayOfMonth.toString(),
            color = if (day.position == DayPosition.MonthDate) {
                if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            } else {
                Color.Gray
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (hasEvents) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(50)
                    )
            )
        }
    }
}

@Composable
fun MonthHeader(month: YearMonth) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Corrected format: YearMonth does not have DayOfWeek information
        Text(
            text = DateTimeFormatter.ofPattern("MMMM yyyy").format(month),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun EventItem(event: Event, onDelete: (Event) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
                event.time?.let {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Time: ${DateTimeFormatter.ofPattern("hh:mm a").format(it)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = { onDelete(event) }) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Event",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEventDialog(
    onDismiss: () -> Unit,
    onEventAdded: (Event) -> Unit,
    initialDate: LocalDate
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var timeInput by remember { mutableStateOf("") } // For time input (e.g., "14:30")
    var selectedDateDialog by remember { mutableStateOf(initialDate) }
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Add New Event",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Event Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = timeInput,
                    onValueChange = { newValue ->
                        timeInput = newValue
                    },
                    label = { Text("Time (HH:MM, optional)") },
                    placeholder = { Text("e.g., 14:30 or 09:00") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Date: ${DateTimeFormatter.ofPattern("MMM dd,yyyy").format(selectedDateDialog)}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clickable { /* In a real app, open a DatePickerDialog here */ },
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Button(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                val parsedTime: LocalTime? = try {
                                    if (timeInput.isNotBlank()) {
                                        // Re-apply strict validation here
                                        if (!timeInput.matches(Regex("^([0-1]?[0-9]|2[0-3]):[0-5][0-9]$"))) {
                                            Toast.makeText(context, "Invalid time format. Please use HH:MM (e.g., 14:30).", Toast.LENGTH_LONG).show()
                                            return@Button // Prevent adding event if format is invalid
                                        }
                                        LocalTime.parse(timeInput, DateTimeFormatter.ofPattern("HH:mm"))
                                    } else null
                                } catch (e: DateTimeParseException) {
                                    Toast.makeText(context, "Invalid time format. Please use HH:MM.", Toast.LENGTH_SHORT).show()
                                    null
                                }

                                if (parsedTime != null || timeInput.isBlank()) { // Proceed if time is valid or not provided
                                    val newEvent = Event(
                                        date = selectedDateDialog,
                                        time = parsedTime,
                                        title = title,
                                        description = description
                                    )
                                    onEventAdded(newEvent)
                                }
                            }
                        },
                        enabled = title.isNotBlank()
                    ) {
                        Text("Add Event")
                    }
                }
            }
        }
    }
}

// Function to schedule a notification (remains the same, uses Event's Long ID)
fun scheduleNotification(context: Context, event: Event) {
    if (event.time == null) return // Only schedule if time is provided

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, EventNotificationReceiver::class.java).apply {
        putExtra("EVENT_ID", event.id.toString()) // Pass ID as String
        putExtra("EVENT_TITLE", event.title)
        putExtra("EVENT_DESCRIPTION", event.description)
    }

    // Use event.id.hashCode() as the request code for the PendingIntent
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        event.id.hashCode(), // Use the Long ID's hash code
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // Set the alarm time
    val eventDateTime = event.date.atTime(event.time)
    val calendar = Calendar.getInstance().apply {
        set(eventDateTime.year, eventDateTime.monthValue - 1, eventDateTime.dayOfMonth,
            eventDateTime.hour, eventDateTime.minute, 0)
        // Clear seconds and milliseconds for exact alarm
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    // Check if the event time is in the future
    if (calendar.timeInMillis <= System.currentTimeMillis()) {
        Log.d("NotificationScheduler", "Event time is in the past or now. Not scheduling notification.")
        Toast.makeText(context, "Cannot schedule notification for past or current time.", Toast.LENGTH_SHORT).show()
        return
    }

    // For Android 12 (API 31) and above, exact alarms require SCHEDULE_EXACT_ALARM permission
    // For older versions, setExactAndAllowWhileIdle is generally preferred for exactness.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
            Log.d("NotificationScheduler", "Exact alarm scheduled for ${event.title} at ${eventDateTime}")
        } else {
            // Fallback for when exact alarm permission is not granted
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(calendar.timeInMillis, null),
                pendingIntent
            )
            Log.w("NotificationScheduler", "Exact alarm permission not granted. Using AlarmClock for ${event.title}.")
            Toast.makeText(context, "Exact alarm permission not granted. Notification might be delayed.", Toast.LENGTH_LONG).show()
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            pendingIntent
        )
        Log.d("NotificationScheduler", "Exact alarm (Doze-aware) scheduled for ${event.title} at ${eventDateTime}")
    } else {
        alarmManager.setExact(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            pendingIntent
        )
        Log.d("NotificationScheduler", "Exact alarm scheduled for ${event.title} at ${eventDateTime}")
    }
    Toast.makeText(context, "Reminder set for ${event.title}!", Toast.LENGTH_SHORT).show()
}

// Function to cancel a scheduled notification (remains the same, uses Event's Long ID)
fun cancelNotification(context: Context, event: Event) {
    if (event.time == null) return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, EventNotificationReceiver::class.java).apply {
        putExtra("EVENT_ID", event.id.toString()) // Pass ID as String
    }

    val pendingIntent = PendingIntent.getBroadcast(
        context,
        event.id.hashCode(), // Use the same request code
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE // Use FLAG_NO_CREATE to not create if it doesn't exist
    )

    pendingIntent?.let {
        alarmManager.cancel(it)
        Log.d("NotificationScheduler", "Cancelled notification for event: ${event.title}")
        Toast.makeText(context, "Reminder cancelled for ${event.title}.", Toast.LENGTH_SHORT).show()
    }
}


@Preview(showBackground = true)
@Composable
fun EventManagerScreenPreview() {
    SimpleEventManagerTheme {
        EventManagerScreen(eventDao = object : EventDao { // Provide a dummy DAO for preview
            override suspend fun insertEvent(event: EventEntity): Long = 0
            override suspend fun deleteEvent(event: EventEntity) {}
            override suspend fun deleteEventById(eventId: Long) {} // Dummy implementation
            override fun getAllEvents(): kotlinx.coroutines.flow.Flow<List<EventEntity>> = kotlinx.coroutines.flow.flowOf(emptyList())
            override fun getEventsForDate(date: String): kotlinx.coroutines.flow.Flow<List<EventEntity>> = kotlinx.coroutines.flow.flowOf(emptyList())
        })
    }
}
