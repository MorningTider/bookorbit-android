package com.bookorbit.feature.dashboard

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeLibrariesTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun patchPreservesGoalWidgetsAndUnknownDashboardFields() {
        val original =
            Json.parseToJsonElement(
                    """{"readingGoal":52,"widgets":[{"id":"fixture"}],"futureField":{"value":1},"libraryIds":[9]}"""
                )
                .jsonObject
        val patch = homeLibraryPatch(original, setOf(3, 1))
        val updated = patch["settings"]!!.jsonObject["dashboardConfig"]!!.jsonObject
        assertEquals(original["readingGoal"], updated["readingGoal"])
        assertEquals(original["widgets"], updated["widgets"])
        assertEquals(original["futureField"], updated["futureField"])
        assertEquals("[1,3]", updated["libraryIds"].toString())
        assertEquals(setOf("dashboardConfig"), patch["settings"]!!.jsonObject.keys)
    }

    @Test
    fun selectionUsesAccessibleLibrariesAndSaveReadsFreshConfig() = runTest {
        val api = mockk<ApiService>()
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } returns AuthUser(1, "fixture")
            }
        val user =
            AuthUser(
                1,
                "fixture",
                settings =
                    AuthSettings(
                        dashboardConfig =
                            Json.parseToJsonElement("""{"libraryIds":[2,999],"readingGoal":10}""")
                                .jsonObject
                    ),
            )
        coEvery { api.getMe() } returns user
        coEvery { api.getLibraries() } returns
            listOf(Library(2, "Fixture", createdAt = "now", updatedAt = "now"))
        coEvery { api.updateHomeSettings(any()) } returns user
        val vm = HomeLibrariesViewModel(api, session)
        vm.open()
        assertEquals(setOf(2), vm.ui.value.selected)
        vm.toggle(999)
        assertEquals(setOf(2), vm.ui.value.selected)
        vm.toggle(2)
        vm.save()
        coVerify(exactly = 2) { api.getMe() }
        coVerify {
            api.updateHomeSettings(homeLibraryPatch(user.settings.dashboardConfig, emptySet()))
        }
        assertTrue(vm.ui.value.saved)
        vm.close()
    }
}
