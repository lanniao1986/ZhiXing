package com.zhixing.app.ui.settings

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zhixing.app.core.common.DateUtils
import com.zhixing.app.core.model.AppMonitorRule
import com.zhixing.app.ui.components.BackHeader
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.CuteSwitch
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.EmptyState
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.SectionTitle
import com.zhixing.app.ui.components.SoftButton
import com.zhixing.app.ui.components.SoftDivider
import com.zhixing.app.ui.components.StepperRow
import com.zhixing.app.ui.components.TagChip
import com.zhixing.app.ui.components.categoryColor
import com.zhixing.app.ui.components.categoryEmoji
import com.zhixing.app.ui.components.categorySoftColor
import com.zhixing.app.ui.components.zxTextFieldColors
import com.zhixing.app.ui.theme.ZXTheme

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenMonitor: () -> Unit,
    onOpenPrivacy: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    vm: SettingsViewModel = hiltViewModel()
) {
    val state by vm.uiState.collectAsState()
    val colors = ZXTheme.colors
    var editing by remember { mutableStateOf<AppRuleItem?>(null) }
    var removing by remember { mutableStateOf<AppRuleItem?>(null) }
    var showAddApps by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showRevokeConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { BackHeader(title = "设置", subtitle = "提醒名单、学习目标与今日流水", onBack = onBack) }

        // 行为守护入口（底部主标签精简后放在这里）
        item {
            CuteCard(onClick = onOpenMonitor, contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge("🛡️", colors.primarySoft, 42.dp, 19)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("行为守护中心", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text("查看权限、运行状态与今日会话", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Text("›", fontSize = 22.sp, color = colors.textFaint)
                }
            }
        }

        // 干预规则：可添加多个需要提醒使用时间的应用
        item {
            SectionTitle(
                title = "干预规则",
                emoji = "🎯",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TagChip("${state.rules.size} 个应用", colors.textSecondary, colors.surfaceSoft)
                        Spacer(Modifier.width(8.dp))
                        SoftButton(
                            text = "添加",
                            onClick = {
                                vm.loadInstalledApps()
                                showAddApps = true
                            },
                            leading = "＋",
                            color = colors.primary,
                            bg = colors.primarySoft,
                            height = 32.dp,
                            fontSize = 12
                        )
                    }
                }
            )
        }
        if (state.rules.isEmpty()) {
            item {
                EmptyState(
                    "还没有提醒应用",
                    "点右上角「＋ 添加」，选择多个需要提醒使用时间的应用；打开后连续使用到点就会弹出小知提醒",
                    showMascot = false
                )
            }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SoftButton(
                        text = "添加提醒应用",
                        onClick = {
                            vm.loadInstalledApps()
                            showAddApps = true
                        },
                        leading = "＋",
                        color = colors.primary,
                        bg = colors.primarySoft,
                        height = 42.dp,
                        fontSize = 13
                    )
                }
            }
        } else {
            items(state.rules, key = { it.rule.id }) { item ->
                RuleCard(
                    item = item,
                    onToggle = { vm.saveRule(item.rule.copy(isEnabled = it)) },
                    onEdit = { editing = item },
                    onRemove = { removing = item }
                )
            }
        }

        // 可选的学习目标应用（默认不设置）
        item {
            SectionTitle(
                title = "学习目标应用",
                emoji = "🎓",
                trailing = { TagChip("可选", colors.lavender, colors.lavenderSoft) }
            )
        }
        item {
            val hasTarget = state.learningTargetPackage != null
            CuteCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge(
                        if (hasTarget) "🎓" else "📚",
                        if (hasTarget) colors.lavenderSoft else colors.surfaceSoft,
                        42.dp,
                        19
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (hasTarget) state.learningTargetLabel.ifBlank { state.learningTargetPackage.orEmpty() }
                            else "未设置",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (hasTarget) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hasTarget) "点「去学习」时优先打开它，帮你更快进入学习状态"
                            else "点「去学习」默认回到知行的今日计划页",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasTarget) {
                        SoftButton(
                            text = "清除",
                            onClick = { vm.clearLearningTarget() },
                            leading = "✕",
                            color = colors.textSecondary,
                            bg = colors.surfaceSoft,
                            height = 36.dp,
                            fontSize = 12
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    SoftButton(
                        text = if (hasTarget) "更换应用" else "选择应用",
                        onClick = {
                            vm.loadInstalledApps()
                            showTargetPicker = true
                        },
                        leading = "🎓",
                        color = colors.primary,
                        bg = colors.primarySoft,
                        height = 36.dp,
                        fontSize = 12
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "留空时，小知提醒里的「去学习」会打开知行的今日计划页；选定后则直接打开该学习应用。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.textFaint
                )
            }
        }

        // 隐私与合规：政策与权限说明可查、同意可撤回（国内应用商店上架要求）
        item {
            SectionTitle(
                title = "隐私与合规",
                emoji = "🔐",
                trailing = { TagChip("不联网 · 本地存储", colors.primary, colors.primarySoft) }
            )
        }
        item {
            CuteCard(contentPadding = PaddingValues(16.dp)) {
                PolicyNavRow(
                    emoji = "📄",
                    title = "隐私政策",
                    desc = "数据只存本机、不联网不上传，点开查看全文",
                    bg = colors.primarySoft,
                    onClick = onOpenPrivacy
                )
                SoftDivider(Modifier.padding(vertical = 10.dp))
                PolicyNavRow(
                    emoji = "🧩",
                    title = "权限使用说明",
                    desc = "使用情况、悬浮提醒、无障碍等逐项用途与关闭方式",
                    bg = colors.skySoft,
                    onClick = onOpenPermissions
                )
                SoftDivider(Modifier.padding(vertical = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge("🚫", colors.surfaceSoft, 42.dp, 19)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("联网状态", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "未申请网络权限 · 无第三方 SDK · 无账号登录 · 数据仅存本机",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SoftButton(
                        text = "撤回同意并退出",
                        onClick = { showRevokeConfirm = true },
                        leading = "↩️",
                        color = colors.danger,
                        bg = colors.dangerSoft,
                        height = 36.dp,
                        fontSize = 12
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "撤回后会立即解除睡眠锁、停止行为守护与监控服务、取消已排程的作息闹钟，并回到首次同意页。你的本机数据不会被上传，是否删除由你决定（卸载即彻底清除）。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.textFaint
                )
            }
        }

        // 今日干预流水
        item {
            SectionTitle(
                title = "今日干预流水",
                emoji = "📜",
                trailing = { TagChip("${state.events.size} 条", colors.textSecondary, colors.surfaceSoft) }
            )
        }
        if (state.events.isEmpty()) {
            item { EmptyState("今天还没有干预记录", "刷应用超过阈值时，提醒和动作都会记录在这里", showMascot = false) }
        } else {
            item {
                CuteCard {
                    val list = state.events.take(30)
                    list.forEachIndexed { index, event ->
                        EventRow(event)
                        if (index < list.size - 1) SoftDivider(Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Mascot(Modifier.height(58.dp).fillMaxWidth(0.16f))
                Spacer(Modifier.height(6.dp))
                Text("知行 · 清醒地度过今天", fontSize = 11.sp, color = colors.textFaint)
            }
        }
    }

    editing?.let { item ->
        RuleEditDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = {
                vm.saveRule(it)
                editing = null
            }
        )
    }

    if (showRevokeConfirm) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirm = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text("撤回同意并退出？", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "撤回后会立即：解除睡眠锁并停止锁定服务；停止行为守护与监控；取消已排程的作息闹钟；回到首次同意页。你的计划、统计等本机数据不会被删除，再次同意即可继续使用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRevokeConfirm = false
                    vm.revokeConsent()
                }) { Text("撤回并退出", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirm = false }) { Text("再想想", color = colors.textSecondary) }
            }
        )
    }

    removing?.let { item ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text("取消提醒「${item.app.appName}」？", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "它会被移出提醒名单，之后打开不会再弹小知提醒；已有的使用记录和统计会保留，随时可以重新添加。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeRule(item)
                    removing = null
                }) { Text("取消提醒", color = colors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text("再想想", color = colors.textSecondary) }
            }
        )
    }

    if (showAddApps) {
        AddAppsDialog(
            apps = state.installedApps,
            loading = state.appsLoading,
            existingPackages = state.rules.map { it.app.packageName }.toSet(),
            onDismiss = { showAddApps = false },
            onConfirm = { picked ->
                vm.addMonitoredApps(picked)
                showAddApps = false
            }
        )
    }

    if (showTargetPicker) {
        LearningTargetPickerDialog(
            apps = state.installedApps,
            loading = state.appsLoading,
            currentPackage = state.learningTargetPackage,
            onDismiss = { showTargetPicker = false },
            onConfirm = { picked ->
                if (picked == null) {
                    vm.clearLearningTarget()
                } else {
                    vm.setLearningTarget(picked.packageName, picked.label)
                }
                showTargetPicker = false
            }
        )
    }
}

@Composable
private fun PolicyNavRow(
    emoji: String,
    title: String,
    desc: String,
    bg: Color,
    onClick: () -> Unit
) {
    val colors = ZXTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiBadge(emoji, bg, 42.dp, 19)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                lineHeight = 17.sp
            )
        }
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 20.sp, color = colors.textFaint)
    }
}

@Composable
private fun RuleCard(
    item: AppRuleItem,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = ZXTheme.colors
    CuteCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(categoryEmoji(item.app.category), categorySoftColor(item.app.category), 40.dp, 18)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                TagChip(
                    "${categoryEmoji(item.app.category)} ${item.app.category}",
                    categoryColor(item.app.category),
                    categorySoftColor(item.app.category)
                )
            }
            CuteSwitch(checked = item.rule.isEnabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSoft)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                "首次 ${item.rule.firstReminderMinutes} 分提醒 · 每 ${item.rule.repeatIntervalMinutes} 分重复 · 延后 ${item.rule.postponeMinutes} 分",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = colors.textSecondary
            )
            Text(
                if (item.rule.maxReminders > 0) "每次使用最多提醒 ${item.rule.maxReminders} 次"
                else "每次使用提醒次数不限",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = colors.textFaint
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftButton(
                text = "取消提醒",
                onClick = onRemove,
                leading = "🗑",
                color = colors.danger,
                bg = colors.dangerSoft,
                height = 36.dp,
                fontSize = 12
            )
            Spacer(Modifier.width(8.dp))
            SoftButton(
                text = "调整规则",
                onClick = onEdit,
                leading = "✏️",
                color = colors.primary,
                bg = colors.primarySoft,
                height = 36.dp,
                fontSize = 12
            )
        }
    }
}

@Composable
private fun EventRow(event: EventItem) {
    val colors = ZXTheme.colors
    val emoji = when (event.event.eventType) {
        "提醒" -> "🔔"
        "延后" -> "⏰"
        "放下" -> "🙌"
        "转学习" -> "📚"
        else -> "📌"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        EmojiBadge(emoji, colors.surfaceSoft, 32.dp, 14)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                event.appName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                buildString {
                    append(event.event.eventType)
                    if (event.event.postponeCount > 0) append(" · 延后 ${event.event.postponeCount} 次")
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint
            )
        }
        Text(
            DateUtils.timeOf(event.event.triggerTime),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textFaint
        )
    }
}

@Composable
private fun RuleEditDialog(
    item: AppRuleItem,
    onDismiss: () -> Unit,
    onSave: (AppMonitorRule) -> Unit
) {
    val colors = ZXTheme.colors
    var first by remember(item.rule.id) { mutableIntStateOf(item.rule.firstReminderMinutes) }
    var repeat by remember(item.rule.id) { mutableIntStateOf(item.rule.repeatIntervalMinutes) }
    var postpone by remember(item.rule.id) { mutableIntStateOf(item.rule.postponeMinutes) }
    var maxReminders by remember(item.rule.id) { mutableIntStateOf(item.rule.maxReminders) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("调整干预规则", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${item.app.appName} · 连续使用到点后弹出提醒，陪你放下手机去学习",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column {
                StepperRow("连续使用多久后提醒", first, { first = it }, min = 1, max = 60, emoji = "⏱️", valueText = "$first 分钟")
                StepperRow("之后每隔多久再提醒", repeat, { repeat = it }, min = 1, max = 60, emoji = "🔁", valueText = "$repeat 分钟")
                StepperRow("点「延后」推迟多久", postpone, { postpone = it }, min = 1, max = 30, emoji = "💤", valueText = "$postpone 分钟")
                StepperRow(
                    "每次使用最多提醒",
                    maxReminders,
                    { maxReminders = it },
                    min = 0,
                    max = 20,
                    emoji = "🔔",
                    valueText = if (maxReminders == 0) "不限" else "$maxReminders 次"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    item.rule.copy(
                        firstReminderMinutes = first.coerceAtLeast(1),
                        repeatIntervalMinutes = repeat.coerceAtLeast(1),
                        postponeMinutes = postpone.coerceAtLeast(1),
                        maxReminders = maxReminders.coerceAtLeast(0)
                    )
                )
            }) { Text("保存", color = colors.primary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        }
    )
}

// ---------- 选择应用弹窗 ----------

@Composable
private fun AppPickerRow(
    item: InstalledAppItem,
    selected: Boolean,
    enabled: Boolean,
    trailingTag: String?,
    multiSelect: Boolean,
    onClick: () -> Unit
) {
    val colors = ZXTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmojiBadge(categoryEmoji(item.category), categorySoftColor(item.category), 34.dp, 15)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.textPrimary else colors.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (enabled) item.category else "已在提醒名单里",
                fontSize = 11.sp,
                color = colors.textFaint,
                maxLines = 1
            )
        }
        if (trailingTag != null) {
            TagChip(trailingTag, colors.primary, colors.primarySoft)
            Spacer(Modifier.width(4.dp))
        }
        if (multiSelect) {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                enabled = enabled,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.primary,
                    uncheckedColor = colors.outline,
                    checkmarkColor = Color.White,
                    disabledCheckedColor = colors.outline,
                    disabledUncheckedColor = colors.outline
                )
            )
        } else {
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled,
                colors = RadioButtonDefaults.colors(
                    selectedColor = colors.primary,
                    unselectedColor = colors.outline
                )
            )
        }
    }
}

@Composable
private fun PickerSearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = ZXTheme.colors
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("搜索应用名称", fontSize = 13.sp, color = colors.textFaint) },
        leadingIcon = { Text("🔍", fontSize = 14.sp) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = zxTextFieldColors()
    )
}

@Composable
private fun PickerEmptyHint(text: String) {
    val colors = ZXTheme.colors
    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}

/** 多选：把多个应用一次性加入提醒名单 */
@Composable
private fun AddAppsDialog(
    apps: List<InstalledAppItem>,
    loading: Boolean,
    existingPackages: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<InstalledAppItem>) -> Unit
) {
    val colors = ZXTheme.colors
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("添加提醒应用", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                Text(
                    "可多选，各自独立计时；连续使用到点后弹出小知提醒",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column {
                PickerSearchField(query = query, onQueryChange = { query = it })
                Spacer(Modifier.height(8.dp))
                when {
                    loading -> PickerEmptyHint("正在读取已安装应用…")
                    filtered.isEmpty() -> PickerEmptyHint(if (apps.isEmpty()) "没有读取到可添加的应用" else "没有匹配的应用")
                    else -> {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                            items(filtered, key = { it.packageName }) { item ->
                                val added = item.packageName in existingPackages
                                val checked = item.packageName in selected
                                AppPickerRow(
                                    item = item,
                                    selected = checked,
                                    enabled = !added,
                                    trailingTag = if (added) "已添加" else null,
                                    multiSelect = true,
                                    onClick = {
                                        if (!added) {
                                            selected = if (checked) selected - item.packageName
                                            else selected + item.packageName
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val count = selected.size
            TextButton(
                onClick = { onConfirm(apps.filter { it.packageName in selected }) },
                enabled = count > 0
            ) {
                Text(
                    if (count == 0) "添加" else "添加 ($count)",
                    color = if (count == 0) colors.textFaint else colors.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        }
    )
}

/** 单选：设置可选的「学习目标应用」（null 表示不设置） */
@Composable
private fun LearningTargetPickerDialog(
    apps: List<InstalledAppItem>,
    loading: Boolean,
    currentPackage: String?,
    onDismiss: () -> Unit,
    onConfirm: (InstalledAppItem?) -> Unit
) {
    val colors = ZXTheme.colors
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(currentPackage) }
    val filtered = remember(apps, query) {
        val q = query.trim()
        if (q.isEmpty()) apps
        else apps.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("选择学习目标应用", color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
                Text(
                    "小知提醒里点「去学习」时，会优先打开这里选定的应用",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column {
                PickerSearchField(query = query, onQueryChange = { query = it })
                Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    item(key = "__none__") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { picked = null }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmojiBadge("📋", colors.surfaceSoft, 34.dp, 15)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "不设置（默认）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text("点「去学习」回到知行的今日计划页", fontSize = 11.sp, color = colors.textFaint)
                            }
                            RadioButton(
                                selected = picked == null,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.primary,
                                    unselectedColor = colors.outline
                                )
                            )
                        }
                        SoftDivider(Modifier.padding(vertical = 4.dp))
                    }
                    when {
                        loading -> item { PickerEmptyHint("正在读取已安装应用…") }
                        filtered.isEmpty() -> item {
                            PickerEmptyHint(if (apps.isEmpty()) "没有读取到已安装应用" else "没有匹配的应用")
                        }
                        else -> items(filtered, key = { it.packageName }) { item ->
                            AppPickerRow(
                                item = item,
                                selected = picked == item.packageName,
                                enabled = true,
                                trailingTag = null,
                                multiSelect = false,
                                onClick = { picked = item.packageName }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(if (picked == null) null else apps.firstOrNull { it.packageName == picked })
            }) { Text("确定", color = colors.primary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        }
    )
}
