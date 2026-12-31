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
    var etaText: String = "",
    var failedItems: List<String> = emptyList(),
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
    var pendingFailureReport by mutableStateOf<com.nexfm.dest.OpReport?>(null)
    private val cancelCallbacks = java.util.concurrent.ConcurrentHashMap<String, () -> Unit>()

    val activeRunningTask: BackgroundTask?
        get() = tasks.firstOrNull { it.status == TaskStatus.RUNNING || it.status == TaskStatus.PENDING }

    val activeCount: Int
        get() = tasks.count { !it.isFinished }

    val overallProgress: Float
        get() {
            val active = tasks.filter { !it.isFinished }
            if (active.isEmpty()) return 0f
            return (active.sumOf { it.progress.toDouble() } / active.size).toFloat().coerceIn(0f, 1f)
        }

    fun registerExternal(
        kind: TaskKind,
        title: String,
        canPause: Boolean = false,
        onCancel: (() -> Unit)? = null,
    ): BackgroundTask {
        val task = BackgroundTask(
            kind = kind,
            title = title,
            status = TaskStatus.RUNNING,
            canPause = canPause,
        )
        tasks.add(0, task)
        if (onCancel != null) cancelCallbacks[task.id] = onCancel
        return task
    }

    fun updateExternal(
        taskId: String,
        done: Int,
        total: Int,
        current: String,
        prog: Float,
        speed: String = "",
        eta: String = "",
    ) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx >= 0) {
            val t = tasks[idx]
            tasks[idx] = t.copy(
                doneItems = done,
                totalItems = total,
                currentItemName = current,
                progress = prog.coerceIn(0f, 1f),
                speedText = speed,
                etaText = eta,
            )
        }
    }

    fun finishExternal(
        taskId: String,
        cancelled: Boolean = false,
        error: String? = null,
        failedItems: List<String> = emptyList(),
    ) {
        cancelCallbacks.remove(taskId)
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx >= 0) {
            val t = tasks[idx]
            tasks[idx] = t.copy(
                status = when {
                    cancelled -> TaskStatus.CANCELLED
                    error != null || failedItems.isNotEmpty() -> TaskStatus.FAILED
                    else -> TaskStatus.COMPLETED
                },
                progress = if (error == null && !cancelled && failedItems.isEmpty()) 1f else t.progress,
                errorMessage = error ?: failedItems.firstOrNull(),
                failedItems = failedItems,
            )
        }
        if (tasks.none { !it.isFinished }) {
            isHiddenRunningOverlayVisible = false
        }
    }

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
            val checkCancel: () -> Boolean = {
                val cur = tasks.find { it.id == task.id }
                cur == null || cur.status == TaskStatus.CANCELLED
            }
            try {
                action({ done, name, prog ->
                    if (checkCancel()) throw IllegalStateException("Dibatalkan")
                    // Hormati status jeda (pause) secara kooperatif
                    while (tasks.find { it.id == task.id }?.status == TaskStatus.PAUSED) {
                        Thread.sleep(150L)
                        if (checkCancel()) throw IllegalStateException("Dibatalkan")
                    }
                    val idx = tasks.indexOfFirst { it.id == task.id }
                    if (idx >= 0) {
                        tasks[idx] = tasks[idx].copy(
                            doneItems = done,
                            currentItemName = name,
                            progress = prog.coerceIn(0f, 1f),
                        )
                    }
                }, checkCancel)
                val idx = tasks.indexOfFirst { it.id == task.id }
                if (idx >= 0 && tasks[idx].status != TaskStatus.CANCELLED) {
                    tasks[idx] = tasks[idx].copy(status = TaskStatus.COMPLETED, progress = 1f)
                }
            } catch (e: Throwable) {
                val idx = tasks.indexOfFirst { it.id == task.id }
                if (idx >= 0 && tasks[idx].status != TaskStatus.CANCELLED) {
                    tasks[idx] = tasks[idx].copy(
                        status = TaskStatus.FAILED,
                        errorMessage = e.message ?: e.toString(),
                    )
                }
            } finally {
                cancelCallbacks.remove(task.id)
                if (tasks.none { !it.isFinished }) {
                    isHiddenRunningOverlayVisible = false
                }
            }
        }
        return task
    }

    fun pauseTask(taskId: String) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx >= 0 && tasks[idx].status == TaskStatus.RUNNING && tasks[idx].canPause) {
            tasks[idx] = tasks[idx].copy(status = TaskStatus.PAUSED)
        }
    }

    fun resumeTask(taskId: String) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx >= 0 && tasks[idx].status == TaskStatus.PAUSED) {
            tasks[idx] = tasks[idx].copy(status = TaskStatus.RUNNING)
        }
    }

    fun cancelTask(taskId: String) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx >= 0) {
            tasks[idx] = tasks[idx].copy(status = TaskStatus.CANCELLED)
        }
        cancelCallbacks.remove(taskId)?.invoke()
        if (tasks.none { !it.isFinished }) {
            isHiddenRunningOverlayVisible = false
        }
    }

    fun cancelAll() {
        val activeIds = tasks.filter { !it.isFinished }.map { it.id }
        activeIds.forEach { cancelTask(it) }
        isHiddenRunningOverlayVisible = false
    }

    fun clearFinished() {
        tasks.removeAll { it.isFinished }
        if (tasks.isEmpty()) {
            isHiddenRunningOverlayVisible = false
        }
    }
}
