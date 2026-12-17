package com.fpvboy.crm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrmTest {
    @Test
    fun startsEmpty() {
        val state = CrmState()
        assertTrue(state.contacts.isEmpty())
        assertTrue(state.deals.isEmpty())
        assertTrue(state.tasks.isEmpty())
        assertEquals(CrmState(), decodeState(null))
    }

    @Test
    fun addsContactAndValidates() {
        var state = CrmState()
        state = state.addContact("Иван Петров", "ООО Ромашка", "Директор", "ivan@romashka.ru", "+7 900 000-00-00")
        assertEquals(1, state.contacts.size)
        assertEquals("Иван Петров", state.contacts.first().name)
        assertEquals(2, state.nextId)
        assertFailsWith<IllegalArgumentException> { state.addContact("   ") }
        assertFailsWith<IllegalArgumentException> { state.addContact("Пётр", email = "bad-email") }
        assertFailsWith<IllegalArgumentException> { state.addContact("Пётр", phone = "1".repeat(31)) }
    }

    @Test
    fun addsDealTaskAndValidatesLinks() {
        var state = CrmState().addContact("Анна")
        val contactId = state.contacts.first().id
        state = state.addDeal("Сайт", 120_000.5, contactId, DealStage.PROPOSAL, "КП отправлено")
        state = state.addTask("Позвонить", "2026-12-20", contactId)
        assertEquals(1, state.deals.size)
        assertEquals(DealStage.PROPOSAL, state.deals.first().stage)
        assertEquals(120_000.5, state.deals.first().amount)
        assertEquals(1, state.tasks.size)
        assertEquals(contactId, state.tasks.first().contactId)

        assertFailsWith<IllegalArgumentException> { state.addDeal("Сделка", 0.0) }
        assertFailsWith<IllegalArgumentException> { state.addDeal("Сделка", 100.0, contactId = 999) }
        assertFailsWith<IllegalArgumentException> { state.addDeal("   ", 100.0) }
        assertFailsWith<IllegalArgumentException> { state.addTask("Задача", "2026-02-30") }
        assertFailsWith<IllegalArgumentException> { state.addTask("   ", "2026-12-20") }
    }

    @Test
    fun deleteContactDetachesDealsAndTasks() {
        var state = CrmState().addContact("Анна").addContact("Илья")
        val anna = state.contacts[0].id
        state = state.addDeal("Сделка", 100.0, anna).addTask("Задача", "2026-12-20", anna)
        state = state.deleteContact(anna)
        assertEquals(1, state.contacts.size)
        assertNull(state.deals.first().contactId)
        assertNull(state.tasks.first().contactId)
        state = state.deleteDeal(state.deals.first().id).deleteTask(state.tasks.first().id)
        assertTrue(state.deals.isEmpty())
        assertTrue(state.tasks.isEmpty())
    }

    @Test
    fun shiftsStageWithinPipeline() {
        var state = CrmState().addDeal("Сделка", 100.0, stage = DealStage.NEW)
        val id = state.deals.first().id
        state = state.shiftDealStage(id, 1)
        assertEquals(DealStage.NEGOTIATION, state.deals.first().stage)
        state = state.shiftDealStage(id, 2)
        assertEquals(DealStage.WON, state.deals.first().stage)
        state = state.shiftDealStage(id, 1)
        assertEquals(DealStage.LOST, state.deals.first().stage)
        assertEquals(DealStage.LOST, state.shiftDealStage(id, 1).deals.first().stage)
        assertEquals(DealStage.LOST, state.shiftDealStage(999, -1).deals.first().stage)
    }

    @Test
    fun togglesTasksAndClears() {
        var state = CrmState().addContact("Анна").addDeal("Сделка", 100.0).addTask("Задача", "2026-12-20")
        state = state.toggleTask(state.tasks.first().id)
        assertTrue(state.tasks.first().done)
        state = state.toggleTask(state.tasks.first().id)
        assertTrue(!state.tasks.first().done)
        val cleared = state.clear()
        assertTrue(cleared.contacts.isEmpty() && cleared.deals.isEmpty() && cleared.tasks.isEmpty())
        assertEquals(1, cleared.nextId)
    }

    @Test
    fun metricsAndStageSummaries() {
        var state = CrmState().addContact("Анна")
        val anna = state.contacts.first().id
        state = state
            .addDeal("Новая", 100_000.0, anna, DealStage.NEW)
            .addDeal("Переговоры", 200_000.0, anna, DealStage.NEGOTIATION)
            .addDeal("Успех", 300_000.0, anna, DealStage.WON)
            .addDeal("Провал", 400_000.0, anna, DealStage.LOST)
            .addTask("Просрочена", "2020-01-01")
            .addTask("Сегодня", "2026-12-17")
            .addTask("Готово", "2020-01-01")
        state = state.toggleTask(state.tasks.first { it.title == "Готово" }.id)

        val metrics = computeMetrics(state, today = "2026-12-17")
        assertEquals(1, metrics.contacts)
        assertEquals(2, metrics.openDeals)
        assertEquals(300_000.0, metrics.pipelineAmount)
        assertEquals(300_000.0, metrics.wonAmount)
        assertEquals(1, metrics.wonCount)
        assertEquals(1, metrics.lostCount)
        assertEquals(50, metrics.winRate)
        assertEquals(2, metrics.openTasks)
        assertEquals(1, metrics.overdueTasks)

        val summaries = stageSummaries(state)
        assertEquals(STAGES, summaries.map { it.stage })
        assertEquals(listOf(1, 1, 0, 1, 1), summaries.map { it.count })
        assertEquals(300_000.0, summaries.first { it.stage == DealStage.WON }.amount)
    }

    @Test
    fun demoHasContactsDealsAndTasks() {
        val state = createDemoState("2026-12-17")
        assertTrue(state.isDemo)
        assertEquals(6, state.contacts.size)
        assertEquals(7, state.deals.size)
        assertEquals(5, state.tasks.size)
        val metrics = computeMetrics(state, "2026-12-17")
        assertEquals(5, metrics.openDeals)
        assertEquals(1, metrics.wonCount)
        assertEquals(1, metrics.lostCount)
        assertEquals(50, metrics.winRate)
        assertEquals(4, metrics.openTasks)
        assertEquals(1, metrics.overdueTasks)
        assertTrue(state.tasks.any { it.done && it.title.startsWith("Подготовить договор") })
        assertEquals(19, state.nextId)
    }

    @Test
    fun filtersAndSorts() {
        var state = CrmState()
            .addContact("Анна Смирнова", "Северный ветер")
            .addContact("Илья Петров", "ТехноЛаб")
        val anna = state.contacts.first().id
        assertEquals(1, filterContacts(state.contacts, "северный").size)
        assertEquals(1, filterContacts(state.contacts, "ИЛЬЯ").size)
        assertEquals(2, filterContacts(state.contacts, "  ").size)

        state = state
            .addTask("Б", "2026-12-20")
            .addTask("А", "2026-12-18")
            .addTask("В", "2026-12-18")
        val done = state.tasks.first { it.title == "Б" }.id
        state = state.toggleTask(done)
        val sorted = sortTasks(state.tasks)
        assertEquals(listOf("А", "В", "Б"), sorted.map { it.title })
        assertEquals(listOf("А", "В"), filterTasks(sorted, TaskFilter.OPEN).map { it.title })
        assertEquals(listOf("Б"), filterTasks(sorted, TaskFilter.DONE).map { it.title })
        assertEquals(3, filterTasks(sorted, TaskFilter.ALL).size)
        assertEquals(1, dealsForContact(state.addDeal("Сделка", 10.0, anna).deals, anna).size)
    }

    @Test
    fun formatsMoneyAndDates() {
        assertEquals("0\u00A0₽", formatMoney(0.0))
        assertEquals("450\u00A0000\u00A0₽", formatMoney(450_000.0))
        assertEquals("120\u00A0000,5\u00A0₽", formatMoney(120_000.5))
        assertEquals("1\u00A0234,56\u00A0₽", formatMoney(1234.56))
        assertEquals("−1\u00A0000\u00A0₽", formatMoney(-1000.0))
        assertEquals(120_000.5, parseAmount("120 000,5"))
        assertEquals(90.0, parseAmount("90"))
        assertNull(parseAmount("0"))
        assertNull(parseAmount("-5"))
        assertNull(parseAmount("abc"))
        assertNull(parseAmount("10.123"))

        assertEquals("17.12", formatDate("2026-12-17"))
        assertTrue(isValidDate("2024-02-29"))
        assertTrue(!isValidDate("2023-02-29"))
        assertTrue(!isValidDate("2026-13-01"))
        assertEquals("2026-12-31", addDaysIso("2026-12-17", 14))
        assertEquals("2026-03-01", addDaysIso("2026-02-28", 1))
        assertEquals("2024-02-29", addDaysIso("2024-02-28", 1))
        assertEquals("2026-12-16", addDaysIso("2026-12-17", -1))
    }

    @Test
    fun encodesAndDecodesState() {
        val state = createDemoState("2026-12-17")
        val raw = encodeState(state)
        assertEquals(state, decodeState(raw))
        assertEquals(CrmState(), decodeState("not json"))
        assertEquals(CrmState(), decodeState("""{"version":2,"nextId":1}"""))
    }
}
