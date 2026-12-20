package com.zhixing.app.ui.privacy

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.app.ui.components.BackHeader
import com.zhixing.app.ui.components.CuteCard
import com.zhixing.app.ui.components.EmojiBadge
import com.zhixing.app.ui.components.Mascot
import com.zhixing.app.ui.components.MascotMood
import com.zhixing.app.ui.components.PillButton
import com.zhixing.app.ui.theme.ZXTheme

/**
 * 首启隐私同意页（国内商店上架要求）：
 * 进入主界面之前，先说明数据只存本机、权限逐项授权、可随时撤回，
 * 勾选同意后才能继续；也可以查看完整《隐私政策》《权限使用说明》，或选择不同意并退出。
 */
@Composable
fun PrivacyGateScreen(
    onAgree: () -> Unit,
    onExit: () -> Unit
) {
    val colors = ZXTheme.colors
    var checked by remember { mutableStateOf(false) }
    var doc by remember { mutableStateOf<PolicyKind?>(null) }
    val opened = doc
    if (opened != null) {
        PolicyDocumentScreen(kind = opened, onBack = { doc = null })
        return
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))
            Mascot(Modifier.size(88.dp), mood = MascotMood.HAPPY, bob = false)
            Spacer(Modifier.height(6.dp))
            Text(
                "欢迎来到知行",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "开始前，想先跟你说清楚这几件事",
                fontSize = 13.sp,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(16.dp))

            CuteCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                PrivacyPoint("🔒", "数据只存在这台手机里", "本应用不申请网络权限，不上传、不共享、不出售；卸载即彻底删除。")
                Spacer(Modifier.height(12.dp))
                PrivacyPoint("🧩", "敏感权限都由你逐项开启", "使用情况访问、悬浮提醒、无障碍（仅睡眠锁按键拦截）等，任何一项都可以拒绝。")
                Spacer(Modifier.height(12.dp))
                PrivacyPoint("🙋", "随时可以撤回同意", "设置页可一键撤回：立即解除睡眠锁、停止守护并清空同意记录。")
            }

            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("查看", fontSize = 13.sp, color = colors.textSecondary)
                PolicyLink("《隐私政策》") { doc = PolicyKind.PRIVACY }
                Text("与", fontSize = 13.sp, color = colors.textSecondary)
                PolicyLink("《权限使用说明》") { doc = PolicyKind.PERMISSION }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .clickable { checked = !checked }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { checked = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.primary,
                        uncheckedColor = colors.outline,
                        checkmarkColor = Color.White
                    )
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    "我已阅读并同意《隐私政策》和《权限使用说明》",
                    modifier = Modifier.weight(1f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.textPrimary
                )
            }

            Spacer(Modifier.height(10.dp))

            PillButton(
                text = "同意并继续",
                onClick = onAgree,
                enabled = checked,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
                fontSize = 16
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onExit) {
                Text("不同意，退出应用", color = colors.textSecondary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PolicyLink(text: String, onClick: () -> Unit) {
    val colors = ZXTheme.colors
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        color = colors.primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun PrivacyPoint(emoji: String, title: String, desc: String) {
    val colors = ZXTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        EmojiBadge(emoji, colors.primarySoft, 36.dp, 16)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 12.sp, lineHeight = 17.sp, color = colors.textSecondary)
        }
    }
}

/** 隐私政策 / 权限说明全文页（首启页内查看，也可从设置页进入） */
@Composable
fun PolicyDocumentScreen(kind: PolicyKind, onBack: () -> Unit) {
    val colors = ZXTheme.colors
    // 首启同意页里打开政策时不在导航栈中，这里拦截系统返回键回到同意页，避免直接退出应用
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp)
    ) {
        BackHeader(
            title = kind.title,
            subtitle = "更新日期 ${PrivacyContent.UPDATED_AT} · 适用 v${PrivacyContent.VERSION_NAME}",
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CuteCard(
                    color = colors.primarySoft,
                    bordered = false,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        if (kind == PolicyKind.PRIVACY) {
                            "知行不联网、不上传：下面所有数据都只保存在你的手机上。"
                        } else {
                            "逐项说明知行申请的权限、用途与关闭方式；不申请的权限也在文末列出。"
                        },
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            items(PrivacyContent.sectionsOf(kind)) { section ->
                CuteCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        section.heading,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    section.lines.forEachIndexed { index, line ->
                        if (index > 0) Spacer(Modifier.height(6.dp))
                        Text(
                            line,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
            item {
                Text(
                    "如对以上内容有疑问，${PrivacyContent.CONTACT_HINT}。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.textFaint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}
