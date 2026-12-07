package com.jarvis.os

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.state.EventBus
import com.jarvis.os.engine.state.OsAction
import com.jarvis.os.engine.state.OsEvent
import com.jarvis.os.engine.state.StateStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateAndActionFlowTest {
    @Test
    fun stateStore_eventBus_andActionEngine_enforceAccessAndPublishEvents() {
        val bus = EventBus().apply {
            publish(OsEvent("BOOT_INIT"))
        }
        val store = StateStore(eventBus = bus)

        store.dispatch(OsAction.SetAccessLevel(5))
        val lowLvlAction = ActionEngine.parseActionString("navigate:health", "req_low", ActionOrigin.USER)
        assertNotNull(lowLvlAction)
        val denied = ActionEngine.authorizeAndExecute(
            action = lowLvlAction!!,
            availableCapabilities = emptySet(),
            accessLevel = store.state().accessLevel
        )
        assertTrue(denied is ActionExecutionResult.Denied)

        store.dispatch(OsAction.SetAccessLevel(30))
        val allowed = ActionEngine.authorizeAndExecute(
            action = lowLvlAction,
            availableCapabilities = emptySet(),
            accessLevel = store.state().accessLevel
        )
        assertTrue(allowed is ActionExecutionResult.Allowed)

        store.dispatch(OsAction.Navigate("health"))
        assertEquals("health", store.state().activeRoute)
        assertTrue(bus.recentEvents(10).size >= 3)

        assertNull(ActionEngine.parseActionString("shell:rm_rf", "req_bad"))
    }
}
