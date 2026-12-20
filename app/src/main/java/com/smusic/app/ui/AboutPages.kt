package com.smusic.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smusic.app.CrashLogger
import com.smusic.app.data.formatSize
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import io.github.suqi8.coui.kmp.basic.CardListGroup as CouiCardListGroup
import io.github.suqi8.coui.kmp.basic.TextButton as CouiTextButton
import io.github.suqi8.coui.kmp.preference.ArrowPreference as CouiArrowPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory as CouiPreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 独立“关于”页，参考 legado-with-MD3 的 MiuixAboutScreen（大 Logo + 版本号 + 分组卡片：
 * 项目主页 / 检查更新 / 开源许可 / 第三方组件 / 免责声明 / 诊断日志），
 * 按三套专属界面分别用 Material / Miuix / COUI 组件实现。
 */

private const val REPO_URL = "https://github.com/liuran203-sudo/S-Music"
private const val RELEASES_URL = "$REPO_URL/releases"

private data class AboutComponent(
    val name: String,
    val version: String,
    val license: String,
    val url: String
)

private val aboutComponents = listOf(
    AboutComponent("Jetpack Compose · Material 3", "BOM 2026.12.00", "Apache-2.0", "https://developer.android.com/jetpack/compose"),
    AboutComponent("AndroidX Media3 · ExoPlayer", "1.6.1", "Apache-2.0", "https://github.com/androidx/media"),
    AboutComponent("Miuix · HyperOS 组件库", "0.9.5-rc06", "Apache-2.0", "https://github.com/compose-miuix-ui/miuix"),
    AboutComponent("COUI · ColorOS 组件库", "2.3.0", "Apache-2.0", "https://github.com/suqi8/coui"),
    AboutComponent("OkHttp", "4.12.0", "Apache-2.0", "https://square.github.io/okhttp/"),
    AboutComponent("Coil", "2.7.0", "Apache-2.0", "https://github.com/coil-kt/coil"),
    AboutComponent("QuickJS Wrapper", "2.4.0", "Apache-2.0", "https://github.com/HarlonWang/quickjs-wrapper"),
    AboutComponent("Kotlin Coroutines", "1.10.2", "Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines")
)

private const val ABOUT_TAGLINE = "个人 Android 音乐播放器 · 兼容落雪音乐（LX Music）自定义音源，内置直连解析与跨平台匹配"
private const val ABOUT_DISCLAIMER = "S-Music 不提供、不存储任何音乐内容。在线歌曲来自用户自行导入的 LX 音源或公开接口，本地歌曲来自设备存储；版权归各唱片公司及音乐人所有。请支持正版音乐，本应用仅供个人学习与技术交流使用。"
private const val ABOUT_PRIVACY = "应用不收集、不上传任何个人信息。搜索历史、歌单、收藏与诊断日志仅保存在本机；导入音源脚本时请自行确认其来源可信。"

private fun openAboutUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun aboutReportSummary(count: Int): String = when (count) {
    0 -> "暂无崩溃报告，运行状态良好"
    1 -> "1 份崩溃 / 异常退出报告"
    else -> "$count 份崩溃 / 异常退出报告"
}

// ───────────────────────── Material 3 ─────────────────────────

@Composable
fun MaterialAboutPage() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val reports = remember(refresh) { CrashLogger.listReports() }
    val colors = rowColors()

    LazyColumn(
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LogoMark(84.dp)
                Spacer(Modifier.height(14.dp))
                Text("S-Music", color = colors.fg, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Coral.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(APP_VERSION, color = Coral, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    ABOUT_TAGLINE,
                    color = colors.fg3,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(vertical = 4.dp)) {
                AboutRow("项目主页", "liuran203-sudo/S-Music", colors) { openAboutUrl(context, REPO_URL) }
                AboutDivider()
                AboutRow("检查更新", "前往 GitHub Releases", colors) { openAboutUrl(context, RELEASES_URL) }
                AboutDivider()
                AboutRow("开源许可", "Apache-2.0 · 见项目 LICENSE", colors) { openAboutUrl(context, "$REPO_URL/blob/main/LICENSE") }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(vertical = 4.dp)) {
                Text(
                    "第三方开源组件",
                    color = colors.fg3,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 4.dp)
                )
                aboutComponents.forEachIndexed { index, comp ->
                    AboutRow(comp.name, "${comp.version} · ${comp.license}", colors) { openAboutUrl(context, comp.url) }
                    if (index != aboutComponents.lastIndex) AboutDivider()
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(16.dp)) {
                Text("免责声明", color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(ABOUT_DISCLAIMER, color = colors.fg2, fontSize = 12.5.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Text("隐私说明", color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(ABOUT_PRIVACY, color = colors.fg2, fontSize = 12.5.sp, lineHeight = 19.sp)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("诊断日志", color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(aboutReportSummary(reports.size), color = colors.fg2, fontSize = 12.sp)
                    }
                    IconButton(onClick = { refresh++ }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            tint = colors.fg3,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (reports.isNotEmpty()) {
                    reports.take(3).forEach { report ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { CrashLogger.shareReport(context, report.file) }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(report.title, color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("${report.timeText} · ${formatSize(report.size)}", color = colors.fg2, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (reports.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = {
                            reports.forEach { CrashLogger.shareReport(context, it.file) }
                            refresh++
                        }) { Text("导出全部", color = Coral, fontSize = 13.sp) }
                        androidx.compose.material3.TextButton(onClick = {
                            CrashLogger.clearReports(context)
                            refresh++
                        }) { Text("清空报告", color = Danger, fontSize = 13.sp) }
                    }
                    androidx.compose.material3.TextButton(onClick = { refresh++ }) {
                        Text("刷新", color = colors.fg2, fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Text(
                "© 2026 liuran203-sudo · S-Music $APP_VERSION",
                color = colors.fg3,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun AboutRow(title: String, value: String, colors: RowColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(value, color = colors.fg2, fontSize = 12.sp)
        }
        Text("›", color = colors.fg3, fontSize = 20.sp)
    }
}

@Composable
private fun AboutDivider() {
    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.7f)))
}

// ───────────────────────── Miuix（HyperOS） ─────────────────────────

@Composable
fun MiuixAboutPage(listModifier: Modifier) {
    val context = LocalContext.current
    val colors = MiuixTheme.colorScheme
    var refresh by remember { mutableIntStateOf(0) }
    val reports = remember(refresh) { CrashLogger.listReports() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(listModifier)
            .verticalScroll(rememberScrollState())
            .padding(top = pageBarTopInset())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
    ) {
        // 大 Logo + 应用名 + 版本号（参考 legado MiuixAboutScreen 的头部）
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LogoMark(84.dp)
            Spacer(Modifier.height(14.dp))
            Text("S-Music", color = colors.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(APP_VERSION, color = colors.onSurfaceVariantSummary, fontSize = 13.5.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                ABOUT_TAGLINE,
                color = colors.onSurfaceVariantSummary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
        MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
            MiuixArrowPreference(
                title = "项目主页",
                summary = "GitHub · liuran203-sudo/S-Music",
                onClick = { openAboutUrl(context, REPO_URL) }
            )
            MiuixArrowPreference(
                title = "检查更新",
                summary = "前往 GitHub Releases",
                onClick = { openAboutUrl(context, RELEASES_URL) }
            )
            MiuixArrowPreference(
                title = "开源许可",
                summary = "Apache-2.0 · 查看 LICENSE",
                onClick = { openAboutUrl(context, "$REPO_URL/blob/main/LICENSE") }
            )
        }
        Spacer(Modifier.height(12.dp))
        MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
            Text(
                "第三方开源组件",
                color = colors.onSurfaceVariantSummary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp)
            )
            aboutComponents.forEach { comp ->
                MiuixArrowPreference(
                    title = comp.name,
                    summary = "${comp.version} · ${comp.license}",
                    onClick = { openAboutUrl(context, comp.url) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("免责声明", color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text(ABOUT_DISCLAIMER, color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Text("隐私说明", color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Text(ABOUT_PRIVACY, color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("诊断日志", color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(aboutReportSummary(reports.size), color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                    }
                    MiuixTextButton(text = "刷新", onClick = { refresh++ })
                }
                if (reports.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    reports.take(3).forEach { report ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { CrashLogger.shareReport(context, report.file) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(report.title, color = colors.onSurface, fontSize = 13.sp)
                                Text("${report.timeText} · ${formatSize(report.size)}", color = colors.onSurfaceVariantSummary, fontSize = 11.5.sp)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MiuixTextButton(text = "导出全部", onClick = {
                            reports.forEach { CrashLogger.shareReport(context, it.file) }
                            refresh++
                        })
                        MiuixTextButton(text = "清空报告", onClick = {
                            CrashLogger.clearReports(context)
                            refresh++
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "© 2026 liuran203-sudo · S-Music $APP_VERSION",
            color = colors.onSurfaceVariantSummary,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ───────────────────────── COUI（ColorOS） ─────────────────────────

@Composable
fun CouiAboutPage(listModifier: Modifier) {
    val context = LocalContext.current
    val colors = COUITheme.colorScheme
    var refresh by remember { mutableIntStateOf(0) }
    val reports = remember(refresh) { CrashLogger.listReports() }

    LazyColumn(
        modifier = listModifier.fillMaxSize().overScrollVertical(),
        contentPadding = rememberPageContentPadding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 18.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LogoMark(84.dp)
                Spacer(Modifier.height(14.dp))
                Text("S-Music", color = colors.labelPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(APP_VERSION, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    ABOUT_TAGLINE,
                    color = colors.labelSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            CouiPreferenceCategory(title = "项目")
            CouiGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(0.dp)
            ) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(title = "项目主页", summary = "GitHub · liuran203-sudo/S-Music", onClick = { openAboutUrl(context, REPO_URL) })
                    }
                    item {
                        CouiArrowPreference(title = "检查更新", summary = "前往 GitHub Releases", onClick = { openAboutUrl(context, RELEASES_URL) })
                    }
                    item {
                        CouiArrowPreference(title = "开源许可", summary = "Apache-2.0 · 查看 LICENSE", onClick = { openAboutUrl(context, "$REPO_URL/blob/main/LICENSE") })
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "第三方开源组件")
            CouiGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(0.dp)
            ) {
                CouiCardListGroup {
                    aboutComponents.forEach { comp ->
                        item {
                            CouiArrowPreference(title = comp.name, summary = "${comp.version} · ${comp.license}", onClick = { openAboutUrl(context, comp.url) })
                        }
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "声明")
            CouiGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(0.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("免责声明", color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(ABOUT_DISCLAIMER, color = colors.labelSecondary, fontSize = 12.5.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("隐私说明", color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(ABOUT_PRIVACY, color = colors.labelSecondary, fontSize = 12.5.sp, lineHeight = 19.sp)
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "诊断日志")
            CouiGlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(0.dp)
            ) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(title = "崩溃与异常退出报告", summary = aboutReportSummary(reports.size), onClick = { refresh++ })
                    }
                    reports.take(3).forEach { report ->
                        item {
                            CouiArrowPreference(
                                title = report.title,
                                summary = "${report.timeText} · ${formatSize(report.size)} · 点击导出",
                                onClick = { CrashLogger.shareReport(context, report.file) }
                            )
                        }
                    }
                    if (reports.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CouiTextButton(text = "导出全部", onClick = {
                                    reports.forEach { CrashLogger.shareReport(context, it.file) }
                                    refresh++
                                })
                                CouiTextButton(text = "清空报告", onClick = {
                                    CrashLogger.clearReports(context)
                                    refresh++
                                })
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "© 2026 liuran203-sudo · S-Music $APP_VERSION",
                color = colors.labelTertiary,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            )
        }
    }
}
