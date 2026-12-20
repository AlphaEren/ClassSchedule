@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.imports

import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.ShareCode
import com.lorat.classschedule.data.TimetableExtractor
import com.lorat.classschedule.data.csvToCourses
import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.parseCsvTimetable
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.WebViewCompat
import com.lorat.classschedule.ui.components.AppButton
import com.lorat.classschedule.ui.components.AppOutlinedButton
import com.lorat.classschedule.ui.components.AppRow
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppTextField
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.components.IconBadge
import com.lorat.classschedule.ui.icons.BackupIcon
import com.lorat.classschedule.ui.icons.FileIcon
import com.lorat.classschedule.ui.icons.ImageIcon
import com.lorat.classschedule.ui.icons.SchoolIcon
import com.lorat.classschedule.ui.readTextFromUri
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 导入课表: 教务系统 / 图片识别 / CSV / 备份文件 / HTML 文件 / 粘贴文本. */
@Composable
fun ImportScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onOpenSchoolImport: () -> Unit,
    onOpenImageImport: () -> Unit,
) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var status by remember { mutableStateOf("") }
    var showPaste by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var html by remember { mutableStateOf<String?>(null) }

    fun report(message: String) {
        val text = Lang.tr(message)
        status = text
        scope.launch { snackbar.showSnackbar(text) }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = context.readTextFromUri(uri)
        if (text.isNullOrBlank()) {
            report("读取文件失败")
            return@rememberLauncherForActivityResult
        }
        val rows = parseCsvTimetable(text, timetable.totalWeeks)
        if (rows == null) {
            report("没解析出课程，请确认是 CSV/Excel 导出的表格")
        } else {
            scope.launch {
                repository.applyImport(
                    courses = csvToCourses(rows, timetable.sectionTimes),
                    archivePrevious = true,
                )
                report("已导入 ${rows.map { it.name }.distinct().size} 门课程（${rows.size} 个时间段）")
            }
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = context.readTextFromUri(uri)
        val backup = text?.let { repository.decodeTimetable(it) }
        if (backup == null) {
            report("备份文件无法识别")
        } else {
            scope.launch {
                repository.restoreBackup(backup)
                report("已恢复备份（${backup.courses.size} 个时间段），并保存为一份新课表")
            }
        }
    }

    val htmlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = context.readTextFromUri(uri)
        if (text.isNullOrBlank()) {
            report("读取 HTML 文件失败")
        } else {
            html = text
            report("正在用识别管线解析 HTML…")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { AppTopBar(title = "导入课表", onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 顶部提示卡
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(MaterialTheme.colorScheme.primary) {
                    SchoolIcon(tint = MaterialTheme.colorScheme.primary, iconSize = 22.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "选择一种方式导入课表",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        "识别与解析都在本机完成，不会上传你的课表。",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }

            AppSection("在线导入") {
                AppRow(
                    title = "从学校教务导入",
                    subtitle = "内置浏览器登录后自动识别，支持 5 级识别管线",
                    value = "推荐",
                    leading = {
                        IconBadge(MaterialTheme.colorScheme.primary) {
                            SchoolIcon(tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = onOpenSchoolImport,
                )
                AppRow(
                    title = "从图片识别课表",
                    subtitle = "选一张课表截图，本机离线识别课程名 / 地点 / 节次",
                    leading = {
                        IconBadge(Color(0xFFE08A2E)) {
                            ImageIcon(tint = Color(0xFFE08A2E))
                        }
                    },
                    onClick = onOpenImageImport,
                )
            }

            AppSection("从文件导入") {
                AppRow(
                    title = "Excel / CSV 文件",
                    subtitle = "列序：课程名称,星期,开始节数,结束节数,老师,地点,周数",
                    leading = {
                        IconBadge(Color(0xFF2F8A92)) {
                            FileIcon(tint = Color(0xFF2F8A92))
                        }
                    },
                    onClick = { csvLauncher.launch(arrayOf("*/*")) },
                )
                AppRow(
                    title = "备份文件",
                    subtitle = "App 导出的 JSON 备份，可完整还原课表与外观",
                    leading = {
                        IconBadge(Color(0xFF7C57D6)) {
                            BackupIcon(tint = Color(0xFF7C57D6))
                        }
                    },
                    onClick = { jsonLauncher.launch(arrayOf("*/*")) },
                )
                AppRow(
                    title = "HTML 文件",
                    subtitle = "教务页面「查看源代码」另存为 HTML 后导入",
                    leading = {
                        IconBadge(Color(0xFF4E7CFF)) {
                            FileIcon(tint = Color(0xFF4E7CFF))
                        }
                    },
                    onClick = { htmlLauncher.launch(arrayOf("*/*")) },
                )
            }

            AppSection("粘贴文本导入") {
                AppOutlinedButton(
                    text = "粘贴 CSV 或备份内容",
                    onClick = { showPaste = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "支持 WakeUp 课程表模板的 CSV 文本、本 App 导出的 JSON 备份与分享口令。",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            AppSection("其它") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppOutlinedButton(
                        text = "载入示例课表",
                        onClick = { scope.launch { repository.loadDemo(); report("已载入示例课表") } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppOutlinedButton(
                        text = "清空本地课表",
                        destructive = true,
                        onClick = {
                            scope.launch {
                                repository.clear()
                                report("已清空本地课表")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (status.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        status,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPaste) {
        AlertDialog(
            onDismissRequest = { showPaste = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("粘贴导入", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    AppTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        label = "CSV 或 JSON 内容",
                        singleLine = false,
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "以 CS1: 开头时按分享口令解析，首字符是 { 时按备份 JSON 解析，否则按 CSV 解析。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val text = pasteText.trim()
                    showPaste = false
                    if (text.isEmpty()) return@TextButton
                    if (ShareCode.looksLike(text)) {
                        val shared = ShareCode.decode(text)
                        if (shared == null) {
                            report("分享口令无法识别")
                        } else {
                            scope.launch {
                                repository.restoreBackup(ShareCode.toTimetable(shared))
                                report("已导入口令课表（${shared.courses.size} 个时间段）")
                            }
                        }
                    } else if (text.startsWith("{")) {
                        val backup = repository.decodeTimetable(text)
                        if (backup == null) {
                            report("备份内容无法识别")
                        } else {
                            scope.launch {
                                repository.restoreBackup(backup)
                                report("已恢复备份（${backup.courses.size} 个时间段），并保存为一份新课表")
                            }
                        }
                    } else {
                        val rows = parseCsvTimetable(text, timetable.totalWeeks)
                        if (rows == null) {
                            report("没解析出课程")
                        } else {
                            scope.launch {
                                repository.applyImport(
                                    courses = csvToCourses(rows, timetable.sectionTimes),
                                    archivePrevious = true,
                                )
                                report("已导入 ${rows.map { it.name }.distinct().size} 门课程")
                            }
                        }
                    }
                }) { Text("导入", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showPaste = false }) { Text("取消") } },
        )
    }

    html?.let { content ->
        HtmlImportRunner(
            html = content,
            totalWeeks = timetable.totalWeeks,
            preset = timetable.school?.parserPreset ?: "auto",
            onResult = { courses, result ->
                html = null
                if (courses == null || courses.isEmpty()) {
                    report("HTML 里没识别出课表（可试试在教务页面直接导入）")
                } else {
                    scope.launch {
                        repository.applyImport(
                            courses = courses,
                            sectionTimes = result?.sectionTimes.orEmpty(),
                            semesterStart = result?.semesterStart.orEmpty(),
                            currentWeek = result?.currentWeek ?: 0,
                            weekCount = result?.weekCount ?: 0,
                            archivePrevious = true,
                        )
                        report("已从 HTML 导入 ${courses.size} 个时间段")
                    }
                }
            },
        )
    }
}

/** Runs the very same scraper pipeline the browser import uses, but on a saved HTML file. */
@Composable
private fun HtmlImportRunner(
    html: String,
    totalWeeks: Int,
    preset: String,
    onResult: (List<Course>?, TimetableExtractor.ScrapeResult?) -> Unit,
) {
    var answered by remember { mutableStateOf(false) }

    fun answer(courses: List<Course>?, result: TimetableExtractor.ScrapeResult?) {
        if (answered) return
        answered = true
        onResult(courses, result)
    }

    LaunchedEffect(html) {
        delay(20_000)
        if (!answered) answer(null, null)
    }

    AndroidView(
        modifier = Modifier.size(1.dp),
        factory = { context ->
            WebView(context).apply {
                WebViewCompat.configure(
                    web = this,
                    headless = true,
                    onPageFinished = {
                        postDelayed({
                            evaluateJavascript(TimetableExtractor.scraperJs(preset)) { raw ->
                                val result = TimetableExtractor.parseScrapeResult(raw)
                                val courses =
                                    if (result.ok) TimetableExtractor.coursesFrom(result, totalWeeks) else emptyList()
                                answer(courses.ifEmpty { null }, result)
                            }
                        }, 800)
                    },
                    onError = { answer(null, null) },
                )
                loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
        },
    )
}
