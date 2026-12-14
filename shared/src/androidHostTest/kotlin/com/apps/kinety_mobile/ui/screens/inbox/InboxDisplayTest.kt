package com.apps.kinety_mobile.ui.screens.inbox

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class InboxDisplayTest {
    @Test
    fun splitsCodeTitleAndCount() {
        val d = buildNotificationDisplay("ticket", "[REV-9DE504] r6tr6e (2 incidencias)", "")
        assertEquals("REV-9DE504", d.code)
        assertEquals("r6tr6e", d.title)
        assertEquals("2 incidencias", d.countLabel)
        assertEquals("Ticket", d.typeLabel)
    }

    @Test
    fun plainTitleIsUntouched() {
        val d = buildNotificationDisplay("mention", "Ana te mencionó en KIN-12", "Revisa el comentario")
        assertNull(d.code)
        assertNull(d.countLabel)
        assertEquals("Ana te mencionó en KIN-12", d.title)
        assertEquals("Mención", d.typeLabel)
        assertEquals("Revisa el comentario", d.detail)
    }

    @Test
    fun dropsDuplicatedNewTicketLabel() {
        val d = buildNotificationDisplay("ticket", "Nuevo ticket: Error al pagar", "Nuevo ticket")
        assertEquals("Error al pagar", d.title)
        assertEquals("", d.detail)
    }

    @Test
    fun keepsTitleWhenOnlyCodeWouldRemain() {
        val d = buildNotificationDisplay("ticket", "[REV-1]", "")
        assertEquals("REV-1", d.code)
        assertEquals("[REV-1]", d.title)
    }

    @Test
    fun hidesDetailThatRepeatsTitle() {
        val d = buildNotificationDisplay("comment", "Nuevo comentario", "nuevo comentario")
        assertEquals("", d.detail)
    }

    @Test
    fun unknownTypeIsHumanized() {
        assertEquals("Sprint cerrado", notificationTypeLabel("sprint_cerrado"))
        assertEquals("Notificación", notificationTypeLabel(""))
    }
}
