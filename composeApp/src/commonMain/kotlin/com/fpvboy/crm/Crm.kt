package com.fpvboy.crm

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.round

const val STATE_KEY = "crm.state.v1"
const val MAX_DEAL_AMOUNT = 1_000_000_000_000.0

fun round2(value: Double): Double = round(value * 100) / 100

@Serializable
enum class DealStage(val label: String, val hint: String) {
    NEW("Новая", "Заявка или первый контакт"),
    NEGOTIATION("Переговоры", "Обсуждаем условия"),
    PROPOSAL("Предложение", "КП или договор отправлены"),
    WON("Успех", "Сделка закрыта в плюс"),
    LOST("Провал", "Сделка не состоялась"),
}

val STAGES: List<DealStage> = listOf(
    DealStage.NEW,
    DealStage.NEGOTIATION,
    DealStage.PROPOSAL,
    DealStage.WON,
    DealStage.LOST,
)

val OPEN_STAGES: List<DealStage> = listOf(DealStage.NEW, DealStage.NEGOTIATION, DealStage.PROPOSAL)

enum class TaskFilter(val label: String) {
    ALL("Все"),
    OPEN("Открытые"),
    DONE("Выполненные"),
}

@Serializable
data class Contact(
    val id: Long,
    val name: String,
    val company: String = "",
    val role: String = "",
    val email: String = "",
    val phone: String = "",
    val createdAt: Long = 0,
)

@Serializable
data class Deal(
    val id: Long,
    val title: String,
    val contactId: Long? = null,
    val amount: Double,
    val stage: DealStage = DealStage.NEW,
    val note: String = "",
    val createdAt: Long = 0,
)

@Serializable
data class Task(
    val id: Long,
    val title: String,
    val dueDate: String,
    val contactId: Long? = null,
    val done: Boolean = false,
    val createdAt: Long = 0,
)

// ---------- dates ----------

private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    var y = year.toLong()
    val m = month.toLong()
    val d = day.toLong()
    y -= if (m <= 2) 1 else 0
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

private fun civilFromDays(z: Long): Triple<Int, Int, Int> {
    val shifted = z + 719468
    val era = (if (shifted >= 0) shifted else shifted - 146096) / 146097
    val doe = shifted - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = mp + if (mp < 10) 3 else -9
    val year = y + if (m <= 2) 1 else 0
    return Triple(year.toInt(), m.toInt(), d.toInt())
}

fun isValidDate(value: String): Boolean {
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value)) return false
    val (y, m, d) = value.split('-').map { it.toIntOrNull() ?: return false }
    if (m !in 1..12 || d !in 1..31) return false
    val (cy, cm, cd) = civilFromDays(daysFromCivil(y, m, d))
    return cy == y && cm == m && cd == d
}

fun addDaysIso(isoDate: String, delta: Int): String {
    val (y, m, d) = isoDate.split('-').map { it.toInt() }
    val (ny, nm, nd) = civilFromDays(daysFromCivil(y, m, d) + delta)
    return "$ny-${nm.toString().padStart(2, '0')}-${nd.toString().padStart(2, '0')}"
}

/** Короткая дата `дд.мм`; некорректную строку возвращает как есть. */
fun formatDate(isoDate: String): String {
    if (!isValidDate(isoDate)) return isoDate
    val parts = isoDate.split('-')
    return "${parts[2]}.${parts[1]}"
}

// ---------- money ----------

fun formatMoney(value: Double): String {
    val rounded = round2(value)
    val absolute = if (rounded < 0) -rounded else rounded
    val scaled = round(absolute * 100).toLong()
    val integerPart = scaled / 100
    val fracPart = scaled % 100
    val digits = integerPart.toString()
    val grouped = buildString {
        for ((index, ch) in digits.withIndex()) {
            if (index > 0 && (digits.length - index) % 3 == 0) append('\u00A0')
            append(ch)
        }
    }
    val frac = when {
        fracPart == 0L -> ""
        fracPart % 10 == 0L -> ",${fracPart / 10}"
        else -> ",${fracPart.toString().padStart(2, '0')}"
    }
    val sign = if (rounded < 0) "−" else ""
    return "$sign$grouped$frac\u00A0₽"
}

fun parseAmount(raw: String): Double? {
    val text = raw.trim().replace(Regex("\\s+"), "").replace(',', '.')
    if (!Regex("^\\d{1,13}(\\.\\d{1,2})?$").matches(text)) return null
    val value = text.toDoubleOrNull() ?: return null
    if (!value.isFinite() || value <= 0 || value > MAX_DEAL_AMOUNT) return null
    return round2(value)
}

// ---------- state ----------

@Serializable
data class CrmState(
    val version: Int = 1,
    val isDemo: Boolean = false,
    val contacts: List<Contact> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val nextId: Long = 1,
) {
    fun addContact(
        name: String,
        company: String = "",
        role: String = "",
        email: String = "",
        phone: String = "",
    ): CrmState {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Укажите имя контакта" }
        require(cleanName.length <= 60) { "Имя не длиннее 60 символов" }
        val cleanCompany = company.trim()
        require(cleanCompany.length <= 80) { "Компания не длиннее 80 символов" }
        val cleanRole = role.trim()
        require(cleanRole.length <= 60) { "Должность не длиннее 60 символов" }
        val cleanEmail = email.trim()
        require(cleanEmail.isEmpty() || (Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(cleanEmail) && cleanEmail.length <= 100)) {
            "Проверьте email"
        }
        val cleanPhone = phone.trim()
        require(cleanPhone.length <= 30) { "Телефон не длиннее 30 символов" }
        val contact = Contact(
            id = nextId,
            name = cleanName,
            company = cleanCompany,
            role = cleanRole,
            email = cleanEmail,
            phone = cleanPhone,
            createdAt = nextId,
        )
        return copy(isDemo = false, contacts = contacts + contact, nextId = nextId + 1)
    }

    fun addDeal(
        title: String,
        amount: Double,
        contactId: Long? = null,
        stage: DealStage = DealStage.NEW,
        note: String = "",
    ): CrmState {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Укажите название сделки" }
        require(cleanTitle.length <= 80) { "Название не длиннее 80 символов" }
        require(amount.isFinite() && amount > 0 && amount <= MAX_DEAL_AMOUNT) { "Сумма должна быть больше нуля" }
        require(contactId == null || contacts.any { it.id == contactId }) { "Контакт не найден" }
        val cleanNote = note.trim()
        require(cleanNote.length <= 120) { "Комментарий не длиннее 120 символов" }
        val deal = Deal(
            id = nextId,
            title = cleanTitle,
            contactId = contactId,
            amount = round2(amount),
            stage = stage,
            note = cleanNote,
            createdAt = nextId,
        )
        return copy(isDemo = false, deals = deals + deal, nextId = nextId + 1)
    }

    fun addTask(title: String, dueDate: String, contactId: Long? = null): CrmState {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Укажите название задачи" }
        require(cleanTitle.length <= 100) { "Название не длиннее 100 символов" }
        val cleanDate = dueDate.trim()
        require(isValidDate(cleanDate)) { "Дата в формате ГГГГ-ММ-ДД" }
        require(contactId == null || contacts.any { it.id == contactId }) { "Контакт не найден" }
        val task = Task(
            id = nextId,
            title = cleanTitle,
            dueDate = cleanDate,
            contactId = contactId,
            createdAt = nextId,
        )
        return copy(isDemo = false, tasks = tasks + task, nextId = nextId + 1)
    }

    fun deleteContact(id: Long): CrmState = copy(
        isDemo = false,
        contacts = contacts.filterNot { it.id == id },
        deals = deals.map { if (it.contactId == id) it.copy(contactId = null) else it },
        tasks = tasks.map { if (it.contactId == id) it.copy(contactId = null) else it },
    )

    fun deleteDeal(id: Long): CrmState = copy(isDemo = false, deals = deals.filterNot { it.id == id })

    fun deleteTask(id: Long): CrmState = copy(isDemo = false, tasks = tasks.filterNot { it.id == id })

    fun setDealStage(id: Long, stage: DealStage): CrmState = copy(
        isDemo = false,
        deals = deals.map { if (it.id == id) it.copy(stage = stage) else it },
    )

    /** Сдвигает сделку на соседний этап воронки; за границами списка ничего не меняет. */
    fun shiftDealStage(id: Long, delta: Int): CrmState {
        val deal = deals.firstOrNull { it.id == id } ?: return this
        val index = STAGES.indexOf(deal.stage)
        val next = STAGES.getOrNull(index + delta) ?: return this
        return setDealStage(id, next)
    }

    fun toggleTask(id: Long): CrmState = copy(
        isDemo = false,
        tasks = tasks.map { if (it.id == id) it.copy(done = !it.done) else it },
    )

    fun clear(): CrmState = CrmState()
}

fun contactName(contacts: List<Contact>, id: Long?): String? {
    if (id == null) return null
    return contacts.firstOrNull { it.id == id }?.name
}

data class CrmMetrics(
    val contacts: Int,
    val openDeals: Int,
    val pipelineAmount: Double,
    val wonAmount: Double,
    val wonCount: Int,
    val lostCount: Int,
    val winRate: Int,
    val openTasks: Int,
    val overdueTasks: Int,
)

fun computeMetrics(state: CrmState, today: String = todayIso()): CrmMetrics {
    val openDeals = state.deals.filter { it.stage in OPEN_STAGES }
    val wonDeals = state.deals.filter { it.stage == DealStage.WON }
    val lostCount = state.deals.count { it.stage == DealStage.LOST }
    val closedCount = wonDeals.size + lostCount
    val openTasks = state.tasks.filterNot { it.done }
    return CrmMetrics(
        contacts = state.contacts.size,
        openDeals = openDeals.size,
        pipelineAmount = round2(openDeals.sumOf { it.amount }),
        wonAmount = round2(wonDeals.sumOf { it.amount }),
        wonCount = wonDeals.size,
        lostCount = lostCount,
        winRate = if (closedCount > 0) (wonDeals.size * 100.0 / closedCount).roundToInt() else 0,
        openTasks = openTasks.size,
        overdueTasks = openTasks.count { it.dueDate < today },
    )
}

private fun Double.roundToInt(): Int = kotlin.math.round(this).toInt()

data class StageSummary(
    val stage: DealStage,
    val count: Int,
    val amount: Double,
)

fun stageSummaries(state: CrmState): List<StageSummary> = STAGES.map { stage ->
    val deals = state.deals.filter { it.stage == stage }
    StageSummary(stage, deals.size, round2(deals.sumOf { it.amount }))
}

fun filterContacts(contacts: List<Contact>, query: String): List<Contact> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return contacts
    return contacts.filter { contact ->
        listOf(contact.name, contact.company, contact.role, contact.email, contact.phone)
            .any { it.lowercase().contains(needle) }
    }
}

fun filterTasks(tasks: List<Task>, filter: TaskFilter): List<Task> = when (filter) {
    TaskFilter.OPEN -> tasks.filterNot { it.done }
    TaskFilter.DONE -> tasks.filter { it.done }
    TaskFilter.ALL -> tasks
}

fun sortTasks(tasks: List<Task>): List<Task> = tasks.sortedWith(
    compareBy<Task> { it.done }.thenBy { it.dueDate }.thenBy { it.id },
)

fun dealsForContact(deals: List<Deal>, contactId: Long): List<Deal> = deals.filter { it.contactId == contactId }

// ---------- demo ----------

fun createDemoState(today: String = todayIso()): CrmState {
    var state = CrmState()

    val anna = state.nextId
    state = state.addContact(
        name = "Анна Смирнова",
        company = "ООО «Северный ветер»",
        role = "Директор по закупкам",
        email = "anna@severny.ru",
        phone = "+7 916 000-11-22",
    )
    val ilya = state.nextId
    state = state.addContact(
        name = "Илья Петров",
        company = "ТехноЛаб",
        role = "CTO",
        email = "ilya@technolab.ru",
        phone = "+7 903 000-22-33",
    )
    val maria = state.nextId
    state = state.addContact(
        name = "Мария Ким",
        company = "Ромашка Ритейл",
        role = "Руководитель маркетинга",
        email = "maria@romashka.ru",
        phone = "+7 925 000-33-44",
    )
    val dmitry = state.nextId
    state = state.addContact(
        name = "Дмитрий Орлов",
        company = "Финтех Плюс",
        role = "Продакт-менеджер",
        email = "dmitry@finplus.ru",
        phone = "+7 911 000-44-55",
    )
    val olga = state.nextId
    state = state.addContact(
        name = "Ольга Волкова",
        company = "Студия «Пиксель»",
        role = "Основатель",
        email = "olga@pixel.studio",
        phone = "+7 921 000-55-66",
    )
    val sergey = state.nextId
    state = state.addContact(
        name = "Сергей Лебедев",
        company = "Логистика 24",
        role = "Операционный директор",
        email = "sergey@log24.ru",
        phone = "+7 926 000-66-77",
    )

    state = state.addDeal("CRM для отдела продаж", 450_000.0, anna, DealStage.NEGOTIATION, "Обсудили интеграцию с 1С")
    state = state.addDeal("Внедрение KPI-дашборда", 280_000.0, ilya, DealStage.PROPOSAL, "КП отправлено")
    state = state.addDeal("Сайт для ритейла", 180_000.0, maria, DealStage.NEW, "Заявка с сайта")
    state = state.addDeal("Мобильное приложение", 620_000.0, dmitry, DealStage.PROPOSAL, "Ждём ответа юристов")
    state = state.addDeal("Брендинг и дизайн-система", 150_000.0, olga, DealStage.WON, "Оплата получена")
    state = state.addDeal("Автоматизация склада", 390_000.0, sergey, DealStage.NEGOTIATION, "Нужна оценка сроков")
    state = state.addDeal("Партнёрская программа", 90_000.0, maria, DealStage.LOST, "Выбрали другого подрядчика")

    state = state.addTask("Позвонить Анне и уточнить бюджет", addDaysIso(today, -1), anna)
    state = state.addTask("Отправить КП Илье", addDaysIso(today, 1), ilya)
    state = state.addTask("Встреча с Дмитрием по срокам", addDaysIso(today, 2), dmitry)
    state = state.addTask("Подготовить договор с Ольгой", addDaysIso(today, -2), olga)
    state = state.addTask("Собрать требования по складу", addDaysIso(today, 4), sergey)
    val doneTask = state.tasks.firstOrNull { it.title.startsWith("Подготовить договор") }
    if (doneTask != null) state = state.toggleTask(doneTask.id)

    return state.copy(isDemo = true)
}

// ---------- persistence ----------

private object StateCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}

fun encodeState(state: CrmState): String = StateCodec.json.encodeToString(state)

fun decodeState(raw: String?): CrmState {
    if (raw == null) return CrmState()
    return runCatching { StateCodec.json.decodeFromString<CrmState>(raw) }
        .getOrNull()
        ?.takeIf { it.version == 1 }
        ?: CrmState()
}

object CrmStore {
    fun load(): CrmState = runCatching { decodeState(LocalStore.get(STATE_KEY)) }.getOrDefault(CrmState())

    fun save(state: CrmState) {
        runCatching { LocalStore.put(STATE_KEY, encodeState(state)) }
    }

    fun clear() {
        runCatching { LocalStore.put(STATE_KEY, null) }
    }
}
