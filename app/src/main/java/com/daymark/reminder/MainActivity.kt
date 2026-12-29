package com.daymark.reminder

import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.daymark.reminder.data.ReminderDatabase
import com.daymark.reminder.domain.CountDelta
import com.daymark.reminder.domain.DeltaDirection
import com.daymark.reminder.domain.MonthCounts
import com.daymark.reminder.domain.MonthlyReport
import com.daymark.reminder.domain.ReminderAnalytics
import com.daymark.reminder.domain.ReminderTask
import com.daymark.reminder.domain.ReminderValidation
import com.daymark.reminder.domain.TaskStatus
import com.daymark.reminder.domain.statusAt
import com.daymark.reminder.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private val Ink = Color(0xFF20312E)
private val Muted = Color(0xFF71817C)
private val Green = Color(0xFF267568)
private val GreenSoft = Color(0xFFE3F1EC)
private val Amber = Color(0xFFCE9140)
private val AmberSoft = Color(0xFFFFF2DE)
private val Red = Color(0xFFC45F5A)
private val RedSoft = Color(0xFFFBE9E7)
private val Page = Color(0xFFF5F6F2)
private val Line = Color(0xFFE6EAE4)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 701)
        }
        setContent { DaymarkTheme { DaymarkApp() } }
    }
}

@Composable
private fun DaymarkTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Green,
        onPrimary = Color.White,
        secondary = Amber,
        background = Page,
        surface = Color.White,
        onSurface = Ink,
        onBackground = Ink,
        outline = Line,
        error = Red,
        surfaceVariant = Color(0xFFEDF1EC),
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private enum class MainTab { TODAY, HISTORY, STATS }
private enum class HistoryFilter { ALL, COMPLETED, INCOMPLETE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaymarkApp() {
    val context = LocalContext.current
    val database = remember { ReminderDatabase(context) }
    val scope = rememberCoroutineScope()
    val snackbars = remember { SnackbarHostState() }
    var tasks by remember { mutableStateOf<List<ReminderTask>>(emptyList()) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var tab by remember { mutableStateOf(MainTab.TODAY) }
    var selectedMonth by remember { mutableStateOf(YearMonth.from(LocalDate.now())) }
    var editorTask by remember { mutableStateOf<ReminderTask?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ReminderTask?>(null) }

    fun refresh() {
        scope.launch {
            tasks = withContext(Dispatchers.IO) { database.allTasks() }
        }
    }

    LaunchedEffect(Unit) {
        tasks = withContext(Dispatchers.IO) { database.allTasks() }
        ReminderScheduler.rescheduleToday(context)
        while (true) {
            now = LocalDateTime.now()
            delay(15_000)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) { database.exportJson() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("无法写入备份文件")
                    }
                }.onSuccess {
                    snackbars.showSnackbar("备份已导出")
                }.onFailure {
                    snackbars.showSnackbar("导出失败：${it.message ?: "未知错误"}")
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("无法读取备份文件")
                    }
                    tasks.forEach { ReminderScheduler.cancel(context, it.id) }
                    val count = withContext(Dispatchers.IO) { database.importJson(json) }
                    refresh()
                    ReminderScheduler.rescheduleToday(context)
                    count
                }.onSuccess {
                    snackbars.showSnackbar("已恢复 $it 条事项")
                }.onFailure {
                    snackbars.showSnackbar("恢复失败：${it.message ?: "备份文件无效"}")
                }
            }
        }
    }

    Scaffold(
        containerColor = Page,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Daymark", fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            when (tab) {
                                MainTab.TODAY -> "把今天过得清楚一点"
                                MainTab.HISTORY -> "回顾每一天的完成情况"
                                MainTab.STATS -> "用数据看见自己的节奏"
                            },
                            color = Muted,
                            fontSize = 12.sp,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = tab == MainTab.TODAY,
                    onClick = { tab = MainTab.TODAY },
                    icon = { Icon(Icons.Filled.TaskAlt, contentDescription = null) },
                    label = { Text("今天") },
                )
                NavigationBarItem(
                    selected = tab == MainTab.HISTORY,
                    onClick = { tab = MainTab.HISTORY },
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    label = { Text("记录") },
                )
                NavigationBarItem(
                    selected = tab == MainTab.STATS,
                    onClick = { tab = MainTab.STATS },
                    icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                    label = { Text("统计") },
                )
            }
        },
        floatingActionButton = {
            if (tab == MainTab.TODAY) {
                FloatingActionButton(
                    onClick = { editorTask = null; showEditor = true },
                    containerColor = Green,
                    contentColor = Color.White,
                ) { Icon(Icons.Filled.Add, contentDescription = "添加待办") }
            }
        },
        snackbarHost = { SnackbarHost(snackbars) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                MainTab.TODAY -> TodayScreen(
                    tasks = tasks,
                    now = now,
                    onCopyYesterday = {
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                database.copyYesterdayToToday(now.toLocalDate())
                            }
                            result.copiedTasks.forEach { ReminderScheduler.schedule(context, it.id) }
                            refresh()
                            val message = when {
                                result.alreadyCopied -> "今天已经复制过昨天的任务"
                                result.noTasksYesterday -> "昨天没有可复制的任务"
                                else -> "已复制 ${result.copiedTasks.size} 项到今天"
                            }
                            snackbars.showSnackbar(message)
                        }
                    },
                    onToggleComplete = { task, checked ->
                        scope.launch {
                            val updated = withContext(Dispatchers.IO) {
                                database.setCompletion(task.id, checked, LocalDateTime.now())
                            }
                            if (updated != null) {
                                if (checked) ReminderScheduler.cancel(context, task.id)
                                else ReminderScheduler.schedule(context, task.id)
                                refresh()
                            }
                        }
                    },
                    onEdit = { task -> editorTask = task; showEditor = true },
                    onDelete = { task -> pendingDelete = task },
                )
                MainTab.HISTORY -> HistoryScreen(
                    tasks = tasks,
                    now = now,
                    month = selectedMonth,
                    onMonthChange = { selectedMonth = it },
                )
                MainTab.STATS -> StatsScreen(
                    tasks = tasks,
                    now = now,
                    month = selectedMonth,
                    onMonthChange = { selectedMonth = it },
                    onExport = { exportLauncher.launch("daymark-backup-${LocalDate.now()}.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/*", "application/*")) },
                )
            }
        }
    }

    if (showEditor) {
        TaskEditorDialog(
            initial = editorTask,
            existingCategories = tasks.map { it.category }.distinct().sorted(),
            today = now.toLocalDate(),
            onDismiss = { showEditor = false },
            onSave = { saved ->
                scope.launch {
                    if (saved.id != 0L && saved.dueDate != LocalDate.now()) {
                        showEditor = false
                        snackbars.showSnackbar("事项已跨日，不能继续编辑")
                        return@launch
                    }
                    if (saved.id != 0L) ReminderScheduler.cancel(context, saved.id)
                    val persisted = withContext(Dispatchers.IO) { database.save(saved) }
                    ReminderScheduler.schedule(context, persisted.id)
                    refresh()
                    showEditor = false
                    snackbars.showSnackbar("事项已保存")
                }
            },
        )
    }

    pendingDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条待办？") },
            text = { Text("“${task.title}”将从历史记录和统计中移除。") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        ReminderScheduler.cancel(context, task.id)
                        withContext(Dispatchers.IO) { database.delete(task.id) }
                        refresh()
                        pendingDelete = null
                    }
                }) { Text("删除", color = Red) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun TodayScreen(
    tasks: List<ReminderTask>,
    now: LocalDateTime,
    onCopyYesterday: () -> Unit,
    onToggleComplete: (ReminderTask, Boolean) -> Unit,
    onEdit: (ReminderTask) -> Unit,
    onDelete: (ReminderTask) -> Unit,
) {
    val today = now.toLocalDate()
    val items = tasks.filter { it.dueDate == today }.sortedWith(compareBy<ReminderTask> { it.completedAt != null }.thenBy { it.dueTime })
    val completed = items.count { it.completedAt != null }
    val pending = items.size - completed
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Green),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(today.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.CHINA)), color = Color.White.copy(alpha = .88f), fontSize = 13.sp)
                    Text("今天的进度", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$completed", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Text(" / ${items.size} 已完成", color = Color.White.copy(alpha = .82f), modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
                    Spacer(Modifier.weight(1f))
                    Text("${if (items.isEmpty()) 0 else completed * 100 / items.size}%", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .23f))) {
                    Box(Modifier.fillMaxWidth(if (items.isEmpty()) 0f else completed.toFloat() / items.size).height(8.dp).clip(CircleShape).background(Color.White))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TinyStat("待完成", pending.toString(), Color.White.copy(alpha = .9f))
                    TinyStat("已完成", completed.toString(), Color.White.copy(alpha = .9f))
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("今日待办", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("只记录今天，不会自动顺延", fontSize = 12.sp, color = Muted)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = {}, label = { Text("${items.size} 项") }, leadingIcon = { Icon(Icons.Filled.TaskAlt, null, modifier = Modifier.size(16.dp)) })
                OutlinedButton(onClick = onCopyYesterday, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(15.dp))
                    Text(" 复制昨天", fontSize = 11.sp)
                }
            }
        }

        if (items.isEmpty()) {
            EmptyState(
                title = "今天还没有待办",
                subtitle = "点击右下角的 +，添加一件要完成的事。",
                icon = { Icon(Icons.Filled.Add, null, tint = Green, modifier = Modifier.size(30.dp)) },
            )
        } else {
            items.forEach { task ->
                TaskCard(
                    task = task,
                    status = task.statusAt(today),
                    late = task.completedAt == null && now.toLocalTime().isAfter(task.dueTime),
                    showActions = true,
                    onToggleComplete = { checked -> onToggleComplete(task, checked) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) },
                )
            }
        }
        Spacer(Modifier.height(72.dp))
    }
}

@Composable
private fun TinyStat(label: String, value: String, tint: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .13f)).padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tint, fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TaskCard(
    task: ReminderTask,
    status: TaskStatus,
    late: Boolean = false,
    showActions: Boolean,
    onToggleComplete: (Boolean) -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val isDone = status == TaskStatus.COMPLETED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showActions && status != TaskStatus.MISSED) {
                Checkbox(checked = isDone, onCheckedChange = { onToggleComplete(it) })
            } else {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        if (isDone) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = null,
                        tint = if (isDone) Green else if (status == TaskStatus.MISSED) Red else Muted,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    task.title,
                    color = if (isDone) Muted else Ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(GreenSoft).padding(horizontal = 7.dp, vertical = 3.dp)) {
                        Text(task.category, color = Green, fontSize = 10.sp, maxLines = 1)
                    }
                    Text("${task.dueDate.format(DateTimeFormatter.ofPattern("MM/dd"))} · ${task.dueTime}", color = Muted, fontSize = 11.sp)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    isDone -> StatusPill("已完成", GreenSoft, Green)
                    status == TaskStatus.MISSED -> StatusPill("未完成", RedSoft, Red)
                    late -> StatusPill("已超时", AmberSoft, Amber)
                    else -> StatusPill("待完成", Color(0xFFF0F2EF), Muted)
                }
                if (showActions && status == TaskStatus.PENDING) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) { Icon(Icons.Filled.Edit, null, tint = Muted, modifier = Modifier.size(16.dp)) }
                        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) { Icon(Icons.Filled.DeleteOutline, null, tint = Muted, modifier = Modifier.size(17.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, background: Color, foreground: Color) {
    Box(Modifier.clip(RoundedCornerShape(20.dp)).background(background).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(text, color = foreground, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HistoryScreen(
    tasks: List<ReminderTask>,
    now: LocalDateTime,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
) {
    var filter by remember(month) { mutableStateOf(HistoryFilter.ALL) }
    var selectedCategory by remember(month) { mutableStateOf("全部分类") }
    val monthTasks = tasks.filter { YearMonth.from(it.dueDate) == month }
    val categories = listOf("全部分类") + monthTasks.map { it.category }.distinct().sorted()
    val visible = monthTasks.filter { task ->
        val status = task.statusAt(now.toLocalDate())
        val matchesStatus = when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.COMPLETED -> status == TaskStatus.COMPLETED
            HistoryFilter.INCOMPLETE -> status != TaskStatus.COMPLETED
        }
        val matchesCategory = selectedCategory == "全部分类" || task.category == selectedCategory
        matchesStatus && matchesCategory
    }.sortedWith(compareByDescending<ReminderTask> { it.dueDate }.thenBy { it.dueTime })
    val grouped = visible.groupBy { it.category }.toSortedMap()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MonthSelector(month, onMonthChange)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SmallCountCard("全部", monthTasks.size, Color(0xFF5E6F69), Modifier.weight(1f))
            SmallCountCard("已完成", monthTasks.count { it.completedAt != null }, Green, Modifier.weight(1f))
            SmallCountCard("未完成", monthTasks.count { it.completedAt == null }, Red, Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("事项明细", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(selected = filter == HistoryFilter.ALL, onClick = { filter = HistoryFilter.ALL }, label = { Text("全部") })
                FilterChip(selected = filter == HistoryFilter.COMPLETED, onClick = { filter = HistoryFilter.COMPLETED }, label = { Text("已完成") })
                FilterChip(selected = filter == HistoryFilter.INCOMPLETE, onClick = { filter = HistoryFilter.INCOMPLETE }, label = { Text("未完成") })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                categories.forEach { category ->
                    FilterChip(selected = selectedCategory == category, onClick = { selectedCategory = category }, label = { Text(category) })
                }
            }
        }
        if (visible.isEmpty()) {
            EmptyState("没有符合条件的记录", "调整月份、状态或分类筛选试试。", icon = { Icon(Icons.Filled.History, null, tint = Green, modifier = Modifier.size(28.dp)) })
        } else {
            grouped.forEach { (category, entries) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(category, color = Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("${entries.size} 项", color = Muted, fontSize = 12.sp)
                    }
                    entries.forEach { task ->
                        TaskCard(task, task.statusAt(now.toLocalDate()), showActions = false)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun MonthSelector(month: YearMonth, onMonthChange: (YearMonth) -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) { Icon(Icons.Filled.ChevronLeft, "上个月") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("${month.year}年${month.monthValue}月", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(if (month == YearMonth.now()) "本月实时统计" else "历史月份", color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { if (month < YearMonth.now()) onMonthChange(month.plusMonths(1)) }, enabled = month < YearMonth.now()) {
                Icon(Icons.Filled.ChevronRight, "下个月", tint = if (month < YearMonth.now()) Ink else Line)
            }
        }
    }
}

@Composable
private fun SmallCountCard(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = Muted, fontSize = 11.sp)
            Text(value.toString(), color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatsScreen(
    tasks: List<ReminderTask>,
    now: LocalDateTime,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val report = remember(tasks, month, now.toLocalDate()) {
        ReminderAnalytics.report(tasks, month, now.toLocalDate())
    }
    val current = report.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MonthSelector(month, onMonthChange)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallCountCard("已完成", current.completed, Green, Modifier.weight(1f))
            SmallCountCard("未完成", current.incomplete, Red, Modifier.weight(1f))
            SmallCountCard("完成率", current.completionRate.toInt().coerceIn(0, 100), Amber, Modifier.weight(1f))
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("与上月对比", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                    if (month == YearMonth.from(now.toLocalDate())) {
                        "本月 1–${current.window.endDay} 日；上月按相同天数比较"
                    } else {
                        "所选月份与上月完整月份比较"
                    },
                    color = Muted,
                    fontSize = 11.sp,
                )
                }
                ComparisonMetric("已完成", report.previous.completed, current.completed, Green, lowerIsBetter = false)
                Divider(color = Line)
                ComparisonMetric("未完成", report.previous.incomplete, current.incomplete, Red, lowerIsBetter = true)
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("月度数量对比", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("柱状图 · 上月与本月", color = Muted, fontSize = 11.sp)
                ComparisonBarChart(report)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(Green, "已完成")
                    LegendDot(Red, "未完成")
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${month.monthValue}月完成分布", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("圆环图 · 当前统计区间", color = Muted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    CompletionDonut(current, Modifier.size(154.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot(Green, "已完成 ${current.completed}")
                        LegendDot(Red, "未完成 ${current.incomplete}")
                        Text("共 ${current.total} 项", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("未完成事项分类", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (current.incompleteByCategory.isEmpty()) {
                    Text("当前没有未完成事项，做得不错。", color = Muted, fontSize = 13.sp)
                } else {
                    current.incompleteByCategory.forEach { (category, count) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Amber))
                            Text(category, color = Ink, modifier = Modifier.padding(start = 9.dp).weight(1f), fontSize = 13.sp)
                            Text("$count 项", color = Red, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("本地数据备份", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("所有记录只保存在这台设备。可导出 JSON 文件，在更换手机时导入恢复。", color = Muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onExport, modifier = Modifier.weight(1f)) { Text("导出备份") }
                    OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text("导入恢复") }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ComparisonMetric(title: String, previous: Int, current: Int, color: Color, lowerIsBetter: Boolean) {
    val delta = CountDelta(previous, current)
    val description = when {
        previous == 0 && current == 0 -> "与上月持平"
        previous == 0 -> "新增 $current 项（上月为 0）"
        delta.direction == DeltaDirection.UNCHANGED -> "与上月持平 · 0%"
        else -> {
            val arrow = if (delta.direction == DeltaDirection.INCREASE) "↑" else "↓"
            val word = if (delta.direction == DeltaDirection.INCREASE) "增加" else "减少"
            "$arrow $word ${"%.1f".format(Locale.US, kotlin.math.abs(delta.percentChange ?: 0.0))}%"
        }
    }
    val favorable = when (delta.direction) {
        DeltaDirection.UNCHANGED -> Muted
        DeltaDirection.INCREASE -> if (lowerIsBetter) Red else Green
        DeltaDirection.DECREASE -> if (lowerIsBetter) Green else Red
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = favorable, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(current.toString(), color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("上月 $previous", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ComparisonBarChart(report: MonthlyReport) {
    val maxValue = max(1, maxOf(report.previous.completed, report.current.completed, report.previous.incomplete, report.current.incomplete))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BarPair("已完成", report.previous.completed, report.current.completed, maxValue, Green)
        BarPair("未完成", report.previous.incomplete, report.current.incomplete, maxValue, Red)
    }
}

@Composable
private fun BarPair(label: String, previous: Int, current: Int, maxValue: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("上月", color = Muted, fontSize = 10.sp, modifier = Modifier.width(30.dp))
            Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color(0xFFF0F2EF))) {
                Box(Modifier.fillMaxWidth(previous.toFloat() / maxValue).height(14.dp).clip(CircleShape).background(color.copy(alpha = .45f)))
            }
            Text(previous.toString(), color = Muted, fontSize = 11.sp, modifier = Modifier.width(25.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("本月", color = Muted, fontSize = 10.sp, modifier = Modifier.width(30.dp))
            Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color(0xFFF0F2EF))) {
                Box(Modifier.fillMaxWidth(current.toFloat() / maxValue).height(14.dp).clip(CircleShape).background(color))
            }
            Text(current.toString(), color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(25.dp))
        }
    }
}

@Composable
private fun CompletionDonut(counts: MonthCounts, modifier: Modifier = Modifier) {
    val total = counts.total
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 19.dp.toPx(), cap = StrokeCap.Round)
            drawArc(Color(0xFFF0F2EF), -90f, 360f, false, style = stroke)
            if (total > 0) {
                val completedSweep = counts.completed.toFloat() / total * 360f
                if (completedSweep > 0f) drawArc(Green, -90f, completedSweep, false, style = stroke)
                val incompleteSweep = counts.incomplete.toFloat() / total * 360f
                if (incompleteSweep > 0f) drawArc(Red, -90f + completedSweep, incompleteSweep, false, style = stroke)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("${counts.completionRate.toInt()}%", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("完成率", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(text, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, icon: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(GreenSoft), contentAlignment = Alignment.Center) { icon() }
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditorDialog(
    initial: ReminderTask?,
    existingCategories: List<String>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (ReminderTask) -> Unit,
) {
    val context = LocalContext.current
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "Work") }
    var dueTime by remember(initial?.id) { mutableStateOf(initial?.dueTime ?: LocalTime.of(18, 0)) }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(.92f),
        title = { Text(if (initial == null) "添加今日待办" else "编辑今日待办", color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("要做什么？") },
                    placeholder = { Text("例如：完成 API 测试用例") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("自定义分类") },
                    placeholder = { Text("例如：Work、Learning、Personal") },
                    singleLine = true,
                )
                if (existingCategories.isNotEmpty()) {
                    Text("已有分类 · 点选填入", color = Muted, fontSize = 11.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        existingCategories.take(8).forEach { item ->
                            AssistChip(onClick = { category = item }, label = { Text(item, fontSize = 11.sp) })
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("最晚完成时间（仅当天）", color = Muted, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> dueTime = LocalTime.of(hour, minute) },
                                dueTime.hour,
                                dueTime.minute,
                                true,
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(18.dp))
                        Text("  ${dueTime.format(DateTimeFormatter.ofPattern("HH:mm"))}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("日期固定为 ${today.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))}，不会跨天。", color = Muted, fontSize = 11.sp)
                }
                error?.let { Text(it, color = Red, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val validation = ReminderValidation.validate(title, category)
                if (validation != null) {
                    error = validation
                } else {
                    onSave(
                        ReminderTask(
                            id = initial?.id ?: 0L,
                            title = title.trim(),
                            category = category.trim(),
                            dueDate = initial?.dueDate ?: today,
                            dueTime = dueTime,
                            completedAt = initial?.completedAt,
                        ),
                    )
                }
            }) { Text("保存", color = Green, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
