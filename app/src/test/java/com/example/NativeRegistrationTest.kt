package com.example

import com.example.registration.FaceStage
import com.example.ui.registration.HeadMovement
import org.junit.Assert.*
import org.junit.Test

class NativeRegistrationTest {
    @Test
    fun registrationErrorsReturnToTheCorrectPage() {
        val errors = com.example.core.network.AcmsErrorParser.parseJsonBody(
            """{"fields":{"email":"TAKEN","documentPhoto":"INVALID"}}""", 422
        ).errors
        assertEquals(listOf("TAKEN"), errors["email"])
        assertEquals(1, com.example.ui.registration.registrationPage("email"))
        assertEquals(2, com.example.ui.registration.registrationPage("documentPhoto"))
        assertEquals(0, com.example.ui.registration.registrationPage("dateOfBirth"))
        assertNotNull(com.example.auth.InputValidator.validateRegistrationPassword("Password۱۲۳"))
        assertNull(com.example.auth.InputValidator.validateRegistrationPassword("Password123"))
    }

    @Test
    fun followsBothOrdersAndRequiresReturnToCenter() {
        for ((stage, pair) in
            listOf(
                FaceStage.YAW to listOf("TURN_LEFT", "TURN_RIGHT"),
                FaceStage.PITCH to listOf("LOOK_DOWN", "LOOK_UP"),
            )) {
            for (steps in listOf(pair, pair.reversed())) {
                val motion = HeadMovement(stage, steps)
                var time = 0L
                fun frame(d: Double): String {
                    time += 110
                    return motion.update(
                        time,
                        if (stage == FaceStage.YAW) .5 + d else .5,
                        if (stage == FaceStage.PITCH) .36 + d else .36,
                    )
                }
                repeat(5) { assertEquals("center", frame(0.0)) }
                assertEquals(steps.first(), frame(0.0))
                steps.forEachIndexed { index, step ->
                    val sign = if (step == pair.first()) 1 else -1
                    frame(0.0)
                    frame(.04 * sign)
                    repeat(2) { assertEquals(step, frame(.12 * sign)) }
                    assertEquals("center", frame(.12 * sign))
                    repeat(2) { assertEquals("center", frame(0.0)) }
                    assertEquals(if (index == 0) steps.last() else "done", frame(0.0))
                }
                assertEquals(steps, motion.prompts.map { it.step })
                assertTrue(motion.prompts[1].t > motion.prompts[0].t)
            }
        }
    }

    @Test
    fun rejectsWrongDirectionAndExpiredPrompt() {
        val motion = HeadMovement(FaceStage.YAW, listOf("TURN_LEFT", "TURN_RIGHT"))
        repeat(6) { motion.update(it * 120L, .5, .4) }
        assertEquals("restart", motion.update(900, .32, .4))
        motion.clear()
        assertTrue(motion.prompts.isEmpty())
        repeat(6) { motion.update(it * 120L, .5, .4) }
        assertEquals("restart", motion.update(15000, .5, .4))
    }
}
