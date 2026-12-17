package com.fpvboy.crm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF05060F)
private val Panel = Color(0xFF0B1024)
private val Panel2 = Color(0xFF111634)
private val Ink = Color(0xFFEEF2FF)
private val Muted = Color(0xFF9AA4C7)
private val Line = Color(0x33A0AFFF)
private val Cyan = Color(0xFF7DE9FF)
private val Violet = Color(0xFF9B8CFF)
private val Mint = Color(0xFF6FE3B6)
private val Gold = Color(0xFFFFCC66)
private val Pink = Color(0xFFFF8AAC)

private val CrmColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Bg,
    secondary = Cyan,
    onSecondary = Bg,
    background = Bg,
    onBackground = Ink,
    surface = Panel,
    onSurface = Ink,
    surfaceVariant = Panel2,
    onSurfaceVariant = Muted,
    outline = Line,
)

private val labelFont = FontFamily.Monospace

private enum class Section(val label: String) {
    OVERVIEW("Обзор"),
    CONTACTS("Контакты"),
    DEALS("Сделки"),
    TASKS("Задачи"),
}

private data class ContactDraft(
    val name: String,
    val company: String,
    val role: String,
    val email: String,
    val phone: String,
)

private data class DealDraft(
    val title: String,
    val amount: Double,
    val stage: DealStage,
    val contactId: Long?,
    val note: String,
)

private data class TaskDraft(
    val title: String,
    val dueDate: String,
    val contactId: Long?,
)

private fun stageColor(stage: DealStage): Color = when (stage) {
    DealStage.NEW -> Cyan
    DealStage.NEGOTIATION -> Violet
    DealStage.PROPOSAL -> Gold
    DealStage.WON -> Mint
    DealStage.LOST -> Pink
}

@Composable
fun App() {
    MaterialTheme(colorScheme = CrmColors) {
        val today = remember { todayIso() }
        var state by remember { mutableStateOf(CrmStore.load()) }
        var section by remember { mutableStateOf(Section.OVERVIEW) }
        var query by remember { mutableStateOf("") }
        var taskFilter by remember { mutableStateOf(TaskFilter.ALL) }
        var showContactForm by remember { mutableStateOf(false) }
        var showDealForm by remember { mutableStateOf(false) }
        var showTaskForm by remember { mutableStateOf(false) }
        var confirmClear by remember { mutableStateOf(false) }
        var notice by remember { mutableStateOf<String?>(null) }

        val applyState: (CrmState) -> Unit = { next ->
            state = next
            CrmStore.save(next)
        }
        val loadDemo = {
            applyState(createDemoState(today))
            notice = "Демо-набор загружен: 6 контактов, 7 сделок, 5 задач."
            confirmClear = false
            Unit
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0A1026), Bg, Color(0xFF070919)))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1040.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CRM", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            if (state.isDemo) {
                                Text(
                                    "Демо-режим",
                                    color = Gold,
                                    fontSize = 10.sp,
                                    fontFamily = labelFont,
                                    modifier = Modifier
                                        .border(1.dp, Color(0x55FFCC66), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text("Контакты, сделки, задачи и воронка продаж", color = Muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "KMP · ${platformName()}",
                        color = Cyan,
                        fontSize = 11.sp,
                        fontFamily = labelFont,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Section.entries.forEach { item ->
                        val suffix = when (item) {
                            Section.CONTACTS -> if (state.contacts.isNotEmpty()) " · ${state.contacts.size}" else ""
                            Section.DEALS -> if (state.deals.isNotEmpty()) " · ${state.deals.size}" else ""
                            Section.TASKS -> {
                                val open = state.tasks.count { !it.done }
                                if (open > 0) " · $open" else ""
                            }
                            Section.OVERVIEW -> ""
                        }
                        ChoiceChip(
                            text = item.label + suffix,
                            selected = section == item,
                            onClick = {
                                section = item
                                confirmClear = false
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WhiteButton("Загрузить демо", onClick = loadDemo)
                    GhostButton("Очистить всё") { confirmClear = true }
                }

                if (confirmClear) {
                    PanelBox {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Удалить все данные CRM?", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Контакты, сделки и задачи будут удалены без возможности отмены. Начнёте с чистого листа.",
                                color = Muted,
                                fontSize = 12.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WhiteButton("Да, очистить") {
                                    CrmStore.clear()
                                    applyState(CrmState())
                                    confirmClear = false
                                    showContactForm = false
                                    showDealForm = false
                                    showTaskForm = false
                                    query = ""
                                    taskFilter = TaskFilter.ALL
                                    notice = "Все данные удалены. Можно начать с нуля."
                                }
                                GhostButton("Отмена") { confirmClear = false }
                            }
                        }
                    }
                }

                if (notice != null) {
                    Surface(
                        color = Color(0x147DE9FF),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x407DE9FF)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(notice.orEmpty(), color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            GhostButton("Скрыть", small = true) { notice = null }
                        }
                    }
                }

                when (section) {
                    Section.OVERVIEW -> OverviewContent(
                        state = state,
                        today = today,
                        onLoadDemo = loadDemo,
                        onOpenSection = { section = it },
                        onToggleTask = { id -> applyState(state.toggleTask(id)) },
                    )

                    Section.CONTACTS -> ContactsContent(
                        state = state,
                        query = query,
                        onQueryChange = { query = it },
                        showForm = showContactForm,
                        onToggleForm = { showContactForm = !showContactForm },
                        onCreate = { draft ->
                            runCatching {
                                state.addContact(draft.name, draft.company, draft.role, draft.email, draft.phone)
                            }.fold(
                                onSuccess = {
                                    applyState(it)
                                    showContactForm = false
                                    null
                                },
                                onFailure = { it.message ?: "Не удалось сохранить контакт" },
                            )
                        },
                        onDelete = { id -> applyState(state.deleteContact(id)) },
                    )

                    Section.DEALS -> DealsContent(
                        state = state,
                        showForm = showDealForm,
                        onToggleForm = { showDealForm = !showDealForm },
                        onCreate = { draft ->
                            runCatching {
                                state.addDeal(draft.title, draft.amount, draft.contactId, draft.stage, draft.note)
                            }.fold(
                                onSuccess = {
                                    applyState(it)
                                    showDealForm = false
                                    null
                                },
                                onFailure = { it.message ?: "Не удалось сохранить сделку" },
                            )
                        },
                        onStage = { id, stage -> applyState(state.setDealStage(id, stage)) },
                        onShift = { id, delta -> applyState(state.shiftDealStage(id, delta)) },
                        onDelete = { id -> applyState(state.deleteDeal(id)) },
                    )

                    Section.TASKS -> TasksContent(
                        state = state,
                        today = today,
                        filter = taskFilter,
                        onFilterChange = { taskFilter = it },
                        showForm = showTaskForm,
                        onToggleForm = { showTaskForm = !showTaskForm },
                        onCreate = { draft ->
                            runCatching {
                                state.addTask(draft.title, draft.dueDate, draft.contactId)
                            }.fold(
                                onSuccess = {
                                    applyState(it)
                                    showTaskForm = false
                                    null
                                },
                                onFailure = { it.message ?: "Не удалось сохранить задачу" },
                            )
                        },
                        onToggle = { id -> applyState(state.toggleTask(id)) },
                        onDelete = { id -> applyState(state.deleteTask(id)) },
                    )
                }

                Text(
                    "CRM KMP · данные хранятся локально · ${state.contacts.size} контактов · ${state.deals.size} сделок · ${state.tasks.size} задач",
                    color = Muted,
                    fontSize = 10.sp,
                    fontFamily = labelFont,
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

// ---------- Overview ----------

@Composable
private fun OverviewContent(
    state: CrmState,
    today: String,
    onLoadDemo: () -> Unit,
    onOpenSection: (Section) -> Unit,
    onToggleTask: (Long) -> Unit,
) {
    val metrics = computeMetrics(state, today)
    val empty = state.contacts.isEmpty() && state.deals.isEmpty() && state.tasks.isEmpty()

    if (empty) {
        PanelBox {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Данных пока нет · 0 контактов, 0 сделок", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Добавьте первый контакт и сделку или загрузите демо-набор, чтобы посмотреть, как работает воронка.",
                    color = Muted,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WhiteButton("Загрузить демо", onClick = onLoadDemo)
                    GhostButton("Добавить контакт") { onOpenSection(Section.CONTACTS) }
                }
            }
        }
        return
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("Контакты", metrics.contacts.toString(), "в базе", Cyan, Modifier.weight(1f))
        MetricCard("Открытые сделки", metrics.openDeals.toString(), "в воронке", Violet, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("Сумма в работе", formatMoney(metrics.pipelineAmount), "открытые сделки", Gold, Modifier.weight(1f))
        MetricCard(
            "Выиграно",
            formatMoney(metrics.wonAmount),
            "${metrics.wonCount} из ${metrics.wonCount + metrics.lostCount} · ${metrics.winRate}%",
            Mint,
            Modifier.weight(1f),
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("Задачи", metrics.openTasks.toString(), "просрочено ${metrics.overdueTasks}", Pink, Modifier.weight(1f))
        MetricCard(
            "Всего сделок",
            state.deals.size.toString(),
            "успех ${metrics.wonCount} · провал ${metrics.lostCount}",
            Cyan,
            Modifier.weight(1f),
        )
    }

    val summaries = stageSummaries(state)
    val maxAmount = summaries.maxOfOrNull { it.amount }?.takeIf { it > 0 } ?: 1.0
    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Сделки по этапам", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            summaries.forEach { summary ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                Modifier
                                    .background(stageColor(summary.stage), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(summary.stage.label, color = Bg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(summary.stage.hint, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "${summary.count} · ${formatMoney(summary.amount)}",
                            color = Ink,
                            fontSize = 11.sp,
                            fontFamily = labelFont,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(Panel2, RoundedCornerShape(999.dp)),
                    ) {
                        if (summary.amount > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth((summary.amount / maxAmount).toFloat().coerceIn(0.02f, 1f))
                                    .height(6.dp)
                                    .background(stageColor(summary.stage), RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }
            }
        }
    }

    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Последние сделки", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                GhostButton("Все сделки", small = true) { onOpenSection(Section.DEALS) }
            }
            val recent = state.deals.sortedByDescending { it.createdAt }.take(5)
            if (recent.isEmpty()) {
                Text("Сделок пока нет — добавьте первую во вкладке «Сделки».", color = Muted, fontSize = 12.sp)
            } else {
                recent.forEach { deal ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(deal.title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(contactName(state.contacts, deal.contactId) ?: "Без контакта", color = Muted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(formatMoney(deal.amount), color = Ink, fontSize = 12.sp, fontFamily = labelFont)
                            Text(deal.stage.label, color = stageColor(deal.stage), fontSize = 10.sp, fontFamily = labelFont)
                        }
                    }
                }
            }
        }
    }

    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ближайшие задачи", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                GhostButton("Все задачи", small = true) { onOpenSection(Section.TASKS) }
            }
            val upcoming = sortTasks(state.tasks).take(5)
            if (upcoming.isEmpty()) {
                Text("Задач пока нет — запланируйте первый звонок или встречу.", color = Muted, fontSize = 12.sp)
            } else {
                upcoming.forEach { task ->
                    TaskRow(
                        task = task,
                        contact = contactName(state.contacts, task.contactId),
                        today = today,
                        onToggle = { onToggleTask(task.id) },
                        onDelete = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, hint: String, accent: Color, modifier: Modifier = Modifier) {
    PanelBox(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = Muted, fontSize = 10.sp, fontFamily = labelFont)
            Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, color = accent, fontSize = 10.sp, fontFamily = labelFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------- Contacts ----------

@Composable
private fun ContactsContent(
    state: CrmState,
    query: String,
    onQueryChange: (String) -> Unit,
    showForm: Boolean,
    onToggleForm: () -> Unit,
    onCreate: (ContactDraft) -> String?,
    onDelete: (Long) -> Unit,
) {
    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Контакты", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "всего ${state.contacts.size} · показано ${filterContacts(state.contacts, query).size}",
                        color = Muted,
                        fontSize = 10.sp,
                        fontFamily = labelFont,
                    )
                }
                Spacer(Modifier.width(8.dp))
                WhiteButton(if (showForm) "Скрыть форму" else "Добавить контакт") { onToggleForm() }
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("Поиск: имя, компания, email, телефон") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (showForm) {
                ContactForm(onSave = onCreate)
            }
        }
    }

    val filtered = filterContacts(state.contacts, query)
    when {
        state.contacts.isEmpty() -> PanelBox {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Контактов пока нет", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Нажмите «Добавить контакт» или загрузите демо-набор в шапке.", color = Muted, fontSize = 12.sp)
            }
        }

        filtered.isEmpty() -> PanelBox {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ничего не найдено", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Попробуйте другой запрос — поиск идёт по имени, компании, должности, email и телефону.", color = Muted, fontSize = 12.sp)
                GhostButton("Сбросить поиск") { onQueryChange("") }
            }
        }

        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            filtered.forEach { contact ->
                ContactCard(
                    contact = contact,
                    deals = dealsForContact(state.deals, contact.id),
                    onDelete = { onDelete(contact.id) },
                )
            }
        }
    }
}

@Composable
private fun ContactForm(onSave: (ContactDraft) -> String?) {
    var name by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Новый контакт", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Имя *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = company,
                onValueChange = { company = it },
                label = { Text("Компания") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Должность") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Телефон") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        FormError(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhiteButton("Сохранить контакт") {
                error = onSave(ContactDraft(name, company, role, email, phone))
            }
        }
    }
}

@Composable
private fun ContactCard(contact: Contact, deals: List<Deal>, onDelete: () -> Unit) {
    val activeCount = deals.count { it.stage in OPEN_STAGES }
    val activeAmount = round2(deals.filter { it.stage in OPEN_STAGES }.sumOf { it.amount })
    Surface(
        color = Panel,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(contact.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    val subtitle = listOf(contact.role, contact.company).filter { it.isNotEmpty() }.joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(subtitle, color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.width(8.dp))
                GhostButton("Удалить", small = true, onClick = onDelete)
            }
            val contactsLine = listOf(contact.email, contact.phone).filter { it.isNotEmpty() }.joinToString("  ·  ")
            if (contactsLine.isNotEmpty()) {
                Text(contactsLine, color = Cyan, fontSize = 11.sp, fontFamily = labelFont)
            }
            Text(
                if (deals.isEmpty()) "Сделок пока нет" else "Сделок: ${deals.size} · в работе $activeCount на ${formatMoney(activeAmount)}",
                color = Muted,
                fontSize = 11.sp,
                fontFamily = labelFont,
            )
        }
    }
}

// ---------- Deals ----------

@Composable
private fun DealsContent(
    state: CrmState,
    showForm: Boolean,
    onToggleForm: () -> Unit,
    onCreate: (DealDraft) -> String?,
    onStage: (Long, DealStage) -> Unit,
    onShift: (Long, Int) -> Unit,
    onDelete: (Long) -> Unit,
) {
    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Сделки", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "всего ${state.deals.size} · сумма ${formatMoney(round2(state.deals.sumOf { it.amount }))}",
                        color = Muted,
                        fontSize = 10.sp,
                        fontFamily = labelFont,
                    )
                }
                Spacer(Modifier.width(8.dp))
                WhiteButton(if (showForm) "Скрыть форму" else "Добавить сделку") { onToggleForm() }
            }
            if (showForm) {
                DealForm(contacts = state.contacts, onSave = onCreate)
            }
        }
    }

    if (state.deals.isEmpty()) {
        PanelBox {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Сделок пока нет", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Добавьте первую сделку и двигайте её по этапам воронки: Новая → Переговоры → Предложение → Успех / Провал.", color = Muted, fontSize = 12.sp)
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.deals.forEach { deal ->
                DealCard(
                    deal = deal,
                    contact = contactName(state.contacts, deal.contactId),
                    onStage = { onStage(deal.id, it) },
                    onShift = { delta -> onShift(deal.id, delta) },
                    onDelete = { onDelete(deal.id) },
                )
            }
        }
    }
}

@Composable
private fun DealForm(contacts: List<Contact>, onSave: (DealDraft) -> String?) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var contactId by remember { mutableStateOf<Long?>(null) }
    var stage by remember { mutableStateOf(DealStage.NEW) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Новая сделка", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.4f),
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Сумма, ₽ *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
        Text("Этап", color = Muted, fontSize = 11.sp, fontFamily = labelFont)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            STAGES.forEach { item ->
                ChoiceChip(text = item.label, selected = stage == item) { stage = item }
            }
        }
        Text("Контакт", color = Muted, fontSize = 11.sp, fontFamily = labelFont)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip(text = "Без контакта", selected = contactId == null) { contactId = null }
            contacts.forEach { contact ->
                ChoiceChip(text = contact.name, selected = contactId == contact.id) { contactId = contact.id }
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Комментарий") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        FormError(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhiteButton("Сохранить сделку") {
                val amount = parseAmount(amountText)
                error = if (amount == null) {
                    "Сумма должна быть больше нуля"
                } else {
                    onSave(DealDraft(title, amount, stage, contactId, note))
                }
            }
        }
    }
}

@Composable
private fun DealCard(
    deal: Deal,
    contact: String?,
    onStage: (DealStage) -> Unit,
    onShift: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val stageIndex = STAGES.indexOf(deal.stage)
    Surface(
        color = Panel,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(deal.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(contact ?: "Без контакта", color = Muted, fontSize = 11.sp)
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(formatMoney(deal.amount), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = labelFont)
                    Text(deal.stage.label, color = stageColor(deal.stage), fontSize = 10.sp, fontFamily = labelFont)
                }
            }
            if (deal.note.isNotEmpty()) {
                Text(deal.note, color = Muted, fontSize = 12.sp)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                STAGES.forEach { stage ->
                    ChoiceChip(
                        text = stage.label,
                        selected = deal.stage == stage,
                        small = true,
                        onClick = { onStage(stage) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GhostButton("← Назад", small = true, enabled = stageIndex > 0) { onShift(-1) }
                    GhostButton("Вперёд →", small = true, enabled = stageIndex < STAGES.lastIndex) { onShift(1) }
                }
                GhostButton("Удалить", small = true, onClick = onDelete)
            }
        }
    }
}

// ---------- Tasks ----------

@Composable
private fun TasksContent(
    state: CrmState,
    today: String,
    filter: TaskFilter,
    onFilterChange: (TaskFilter) -> Unit,
    showForm: Boolean,
    onToggleForm: () -> Unit,
    onCreate: (TaskDraft) -> String?,
    onToggle: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    PanelBox {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Задачи", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "открытых ${state.tasks.count { !it.done }} · выполнено ${state.tasks.count { it.done }}",
                        color = Muted,
                        fontSize = 10.sp,
                        fontFamily = labelFont,
                    )
                }
                Spacer(Modifier.width(8.dp))
                WhiteButton(if (showForm) "Скрыть форму" else "Добавить задачу") { onToggleForm() }
            }
            if (showForm) {
                TaskForm(contacts = state.contacts, today = today, onSave = onCreate)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TaskFilter.entries.forEach { item ->
                    ChoiceChip(text = item.label, selected = filter == item) { onFilterChange(item) }
                }
            }
        }
    }

    val visible = filterTasks(sortTasks(state.tasks), filter)
    when {
        state.tasks.isEmpty() -> PanelBox {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Задач пока нет", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Нажмите «Добавить задачу» — укажите срок и контакт, к которому она относится.", color = Muted, fontSize = 12.sp)
            }
        }

        visible.isEmpty() -> PanelBox {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (filter == TaskFilter.DONE) "Выполненных задач пока нет" else "Открытых задач нет",
                    color = Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("Переключите фильтр, чтобы увидеть остальные задачи.", color = Muted, fontSize = 12.sp)
            }
        }

        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            visible.forEach { task ->
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Line),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        TaskRow(
                            task = task,
                            contact = contactName(state.contacts, task.contactId),
                            today = today,
                            onToggle = { onToggle(task.id) },
                            onDelete = { onDelete(task.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskForm(contacts: List<Contact>, today: String, onSave: (TaskDraft) -> String?) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(today) }
    var contactId by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Новая задача", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.5f),
            )
            OutlinedTextField(
                value = dueDate,
                onValueChange = { dueDate = it },
                label = { Text("Срок ГГГГ-ММ-ДД *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
        }
        Text("Контакт", color = Muted, fontSize = 11.sp, fontFamily = labelFont)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceChip(text = "Без контакта", selected = contactId == null) { contactId = null }
            contacts.forEach { contact ->
                ChoiceChip(text = contact.name, selected = contactId == contact.id) { contactId = contact.id }
            }
        }
        FormError(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhiteButton("Сохранить задачу") {
                error = onSave(TaskDraft(title, dueDate, contactId))
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: Task,
    contact: String?,
    today: String,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val overdue = !task.done && task.dueDate < today
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (task.done) {
            WhiteButton("↺", small = true, onClick = onToggle)
        } else {
            GhostButton("✓", small = true, onClick = onToggle)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                task.title,
                color = if (task.done) Muted else Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildString {
                append("срок ${formatDate(task.dueDate)}")
                if (contact != null) append(" · $contact")
                if (task.done) append(" · выполнено")
                else if (overdue) append(" · просрочено")
            }
            Text(
                meta,
                color = if (overdue) Pink else if (task.done) Muted else Gold,
                fontSize = 10.sp,
                fontFamily = labelFont,
            )
        }
        if (onDelete != null) {
            GhostButton("Удалить", small = true, onClick = onDelete)
        }
    }
}

// ---------- shared ----------

@Composable
private fun FormError(error: String?) {
    if (error != null) {
        Text(error, color = Color(0xFFFFB3C7), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PanelBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(20.dp)),
        content = content,
    )
}

@Composable
private fun WhiteButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Bg,
            disabledContainerColor = Color(0xFF2A3350),
            disabledContentColor = Muted,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = if (small) 12.dp else 16.dp,
            vertical = if (small) 6.dp else 9.dp,
        ),
        modifier = modifier,
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = if (small) 12.sp else 13.sp)
    }
}

@Composable
private fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = Ink,
            disabledContentColor = Muted,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = if (small) 12.dp else 14.dp,
            vertical = if (small) 6.dp else 7.dp,
        ),
        modifier = modifier,
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color.White else Panel2,
            contentColor = if (selected) Bg else Ink,
        ),
        border = if (selected) null else BorderStroke(1.dp, Line),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = if (small) 10.dp else 12.dp,
            vertical = if (small) 4.dp else 6.dp,
        ),
    ) {
        Text(text, fontSize = if (small) 11.sp else 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}
