// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
internal interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY at, id") suspend fun all(): List<ReminderEntity>

    @Insert suspend fun insert(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET at = :at, state = :state WHERE id = :id")
    suspend fun move(id: Long, at: Long, state: String): Int

    @Query("UPDATE reminders SET state = :state WHERE id = :id")
    suspend fun mark(id: Long, state: String)

    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: Long)

    @Query("DELETE FROM reminders") suspend fun deleteAll()
}
