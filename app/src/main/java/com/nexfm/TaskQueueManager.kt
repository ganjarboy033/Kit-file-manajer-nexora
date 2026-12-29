package com.nexfm

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class TaskKind(val label: String) {
    COPY("Menyalin"),
    MOVE("Memindahkan"),
    DELETE("Menghapus"),
    EXTRACT("Mengekstrak Arsip"),
    COMPRESS("Mengompres Arsip"),
}

enum class TaskStatus { PENDING, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

data class BackgroundTask(
    val id: String = UUID.randomUUID().toString(),
    val kind: TaskKind,
    val title: String,
    val totalItems: Int = 0,
    var doneItems: Int = 0,
    var currentItemName: String = "",
    var progress: Float = 0f, // 0f .. 1f
    var status: TaskStatus = TaskStatus.PENDING,
    var speedText: String = "",
    var errorMessage: String? = null,
    val canPause: Boolean = true,
    val canCancel: Boolean = true,
    val targetFile: File? = null,
    val startTime: Long = System.currentTimeMillis(),
) {
    val isFinished: Boolean get() = status == TaskStatus.COMPLETED || status == TaskStatus.FAILED || status == TaskStatus.CANCELLED
}

/** Pengelola antrean tugas background terpusat untuk operasi file berat NexFM. */
object TaskQueueManager {
    val tasks = mutableStateListOf<BackgroundTask>()
    var isSheetOpen by mutableStateOf(false)
    var isHiddenRunningOverlayVisible by mutableStateOf(false)

    val activeRunningTask: BackgroundTask?
        get() = tasks.firstOrNull { it.status == TaskStatus.RUNNING || it.status == TaskStatus.PENDING }

    val activeCount: Int
        get() = tasks.count { !it.isFinished }

    fun enqueue(
        kind: TaskKind,
        title: String,
        totalItems: Int = 0,
        targetFile: File? = null,
        action: suspend (update: (done: Int, current: String, prog: Float) -> Unit, checkCancel: () -> Boolean) -> Unit,
    ): BackgroundTask {
        val task = BackgroundTask(
            kind = kind,
            title = title,
            totalItems = totalItems,
            targetFile = targetFile,
            status = TaskStatus.RUNNING,
        )
        tasks.add(0, task)
        isHiddenRunningOverlayVisible = true

        CoroutineScope(Dispatchers.IO).launch {
            var cancelled = false
            val checkCancel: () -> Boolean = {
                task.status == TaskStatus.CANCELLED || cancelled
            }
            try {
                action({ done, name, prog ->
                    if (checkCancel()) throw IllegalStateException("Dibatalkan")
                    task.doneItems = done
                    task.currentItemName = name
                    task.progress = prog.coerceIn(0f, 1f)
                }, checkCancel)
                task.status = TaskStatus.COMPLETED
                task.progress = 1f
            } catch (e: Throwable) {
                if (task.status != TaskStatus.CANCELLED) {
                    task.status = TaskStatus.FAILED
                    task.errorMessage = e.message ?: e.toString()
                }
            } finally {
                if (tasks.none { !it.isFinished }) {
                    isHiddenRunningOverlayVisible = false
                }
            }
        }
        return task
    }

    fun pauseTask(taskId: String) {
        tasks.find { it.id == taskId }?.let {
            if (it.status == TaskStatus.RUNNING) it.status = TaskStatus.PAUSED
        }
    }

    fun resumeTask(taskId: String) {
        tasks.find { it.id == taskId }?.let {
            if (it.status == TaskStatus.PAUSED) it.status = TaskStatus.RUNNING
        }
    }

    fun cancelTask(taskId: String) {
        tasks.find { it.id == taskId }?.let {
            it.status = TaskStatus.CANCELLED
        }
        if (tasks.none { !it.isFinished }) {
            isHiddenRunningOverlayVisible = false
        }
    }

    fun clearFinished() {
        tasks.removeAll { it.isFinished }
        if (tasks.isEmpty()) {
            isHiddenRunningOverlayVisible = false
        }
    }
}
