package com.android.core.assessment.data

import com.android.core.assessment.data.dto.AppSwitchResultDto
import com.android.core.assessment.model.AppSwitchResult
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The `result` of an app-switch report, the same for an exam and a quiz attempt. */
class AppSwitchMappingTest {

    private val gson = Gson()

    @Test
    fun `a report reads the count, the warnings left and the lock`() {
        val dto = gson.fromJson(
            """{"appSwitchCount":3,"remainingWarnings":0,"locked":true}""",
            AppSwitchResultDto::class.java,
        )

        assertEquals(AppSwitchResult(appSwitchCount = 3, remainingWarnings = 0, locked = true), dto.toDomainOrNull())
    }

    @Test
    fun `missing warnings and lock read as none`() {
        val dto = gson.fromJson("""{"appSwitchCount":1}""", AppSwitchResultDto::class.java)

        assertEquals(AppSwitchResult(appSwitchCount = 1, remainingWarnings = 0, locked = false), dto.toDomainOrNull())
    }

    /** Without the count there is nothing to warn about or lock on. */
    @Test
    fun `a report with no count is dropped`() {
        val dto = gson.fromJson("""{"remainingWarnings":2,"locked":false}""", AppSwitchResultDto::class.java)

        assertNull(dto.toDomainOrNull())
    }
}
