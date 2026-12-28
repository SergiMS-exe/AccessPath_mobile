package org.s3m4su.accesspath.ui.profile

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.s3m4su.accesspath.data.api.FitApi
import org.s3m4su.accesspath.data.api.PriorityDto
import org.s3m4su.accesspath.test.TestResets
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PrioritiesViewModelTest {

    @BeforeTest fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestResets.all()
    }

    @AfterTest fun teardown() {
        Dispatchers.resetMain()
        TestResets.all()
    }

    private val item = PriorityDto(
        criterionKey = "aseos.existe",
        prompt = "¿Hay aseo adaptado?",
        level = "imprescindible",
        default = "imprescindible",
        custom = false
    )

    @Test
    fun `load stores priorities`() = runTest {
        FitApi.prioritiesOverride = { Result.success(listOf(item)) }
        val vm = PrioritiesViewModel()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf(item), vm.state.value.items)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `load failure shows error`() = runTest {
        FitApi.prioritiesOverride = { Result.failure(RuntimeException("sin red")) }
        val vm = PrioritiesViewModel()
        assertFalse(vm.state.value.loading)
        assertEquals("sin red", vm.state.value.error)
        assertTrue(vm.state.value.items.isEmpty())
    }

    @Test
    fun `setLevel sends the change and marks it custom`() = runTest {
        FitApi.prioritiesOverride = { Result.success(listOf(item)) }
        var sent: Pair<String, String>? = null
        FitApi.setPriorityOverride = { key, level ->
            sent = key to level
            Result.success(Unit)
        }
        val vm = PrioritiesViewModel()
        vm.setLevel(item, "preferible")
        assertEquals("aseos.existe" to "preferible", sent)
        val updated = vm.state.value.items.first()
        assertEquals("preferible", updated.level)
        assertTrue(updated.custom)
        assertTrue(vm.state.value.updating.isEmpty())
    }

    @Test
    fun `setLevel ignores the same level and keeps items on failure`() = runTest {
        FitApi.prioritiesOverride = { Result.success(listOf(item)) }
        FitApi.setPriorityOverride = { _, _ -> error("no deberia llamarse") }
        val vm = PrioritiesViewModel()
        vm.setLevel(item, "imprescindible")
        assertTrue(vm.state.value.updating.isEmpty())

        FitApi.setPriorityOverride = { _, _ -> Result.failure(RuntimeException("no se pudo")) }
        vm.setLevel(item, "no_afecta")
        assertEquals("imprescindible", vm.state.value.items.first().level)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `reset calls api and reloads defaults`() = runTest {
        var resetCalled = false
        var loadCalls = 0
        FitApi.prioritiesOverride = {
            loadCalls++
            Result.success(
                if (loadCalls == 1) listOf(item.copy(level = "preferible", custom = true))
                else listOf(item)
            )
        }
        FitApi.resetOverride = {
            resetCalled = true
            Result.success(Unit)
        }
        val vm = PrioritiesViewModel()
        assertEquals("preferible", vm.state.value.items.first().level)
        vm.reset()
        assertTrue(resetCalled)
        assertEquals("imprescindible", vm.state.value.items.first().level)
        assertFalse(vm.state.value.resetting)
        assertEquals("Prioridades restablecidas.", vm.state.value.message)
    }

    @Test
    fun `reset failure stores error`() = runTest {
        FitApi.prioritiesOverride = { Result.success(listOf(item)) }
        FitApi.resetOverride = { Result.failure(RuntimeException("fallo")) }
        val vm = PrioritiesViewModel()
        vm.reset()
        assertEquals("fallo", vm.state.value.error)
        assertFalse(vm.state.value.resetting)
    }
}
