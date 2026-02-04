// EventEntity.kt
package com.example.simpleeventmanager

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime

// We'll use a TypeConverter for LocalDate and LocalTime later as Room doesn't natively support them.
// For now, we'll store them as String or Long (for epoch seconds). Let's use String for simplicity.

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0, // Room needs a primary key, autoGenerate for new entries
    val date: String, // Storing LocalDate as String (YYYY-MM-DD)
    val time: String?, // Storing LocalTime as String (HH:MM), nullable
    val title: String,
    val description: String
)

// Helper functions to convert between our Event data class and EventEntity
fun Event.toEntity(): EventEntity {
    return EventEntity(

        date = this.date.toString(), // Convert LocalDate to String
        time = this.time?.toString(), // Convert LocalTime to String, if not null
        title = this.title,
        description = this.description
    )
}

// Function to convert EventEntity back to Event
fun EventEntity.toEvent(): Event {
    return Event(

        id = this.id, // Convert Room's Long ID to String for Event's UUID string
        date = LocalDate.parse(this.date), // Convert String back to LocalDate
        time = this.time?.let { LocalTime.parse(it) }, // Convert String back to LocalTime, if not null
        title = this.title,
        description = this.description
    )
}