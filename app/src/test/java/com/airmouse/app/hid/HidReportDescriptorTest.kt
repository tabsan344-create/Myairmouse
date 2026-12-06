package com.airmouse.app.hid

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HidReportDescriptorTest {

    @Test
    fun descriptor_containsBothMouseAndKeyboardCollectionsWithReportIds() {
        val desc = HidReportDescriptor.DESCRIPTOR
        assertTrue("Descriptor must not be empty", desc.size > 60)

        var foundMouseId = false
        var foundKeyboardId = false
        for (i in 0 until desc.size - 1) {
            if (desc[i] == 0x85.toByte() && desc[i + 1] == 0x01.toByte()) {
                foundMouseId = true
            }
            if (desc[i] == 0x85.toByte() && desc[i + 1] == 0x02.toByte()) {
                foundKeyboardId = true
            }
        }
        assertTrue("Missing Mouse Report ID 1", foundMouseId)
        assertTrue("Missing Keyboard Report ID 2", foundKeyboardId)
    }

    @Test
    fun mouseOnlyDescriptor_containsMouseReportIdWithoutKeyboard() {
        val desc = HidReportDescriptor.MOUSE_ONLY_DESCRIPTOR
        assertTrue("Mouse-only descriptor must not be empty", desc.size > 30)
        var foundMouseId = false
        var foundKeyboardId = false
        for (i in 0 until desc.size - 1) {
            if (desc[i] == 0x85.toByte() && desc[i + 1] == 0x01.toByte()) foundMouseId = true
            if (desc[i] == 0x85.toByte() && desc[i + 1] == 0x02.toByte()) foundKeyboardId = true
        }
        assertTrue("Missing Mouse Report ID 1", foundMouseId)
        assertTrue("Mouse-only descriptor must not include Keyboard Report ID 2", !foundKeyboardId)
    }

    @Test
    fun buildMouseReport_clampsSignedMovementAndMasksButtons() {
        val report = HidReportDescriptor.buildMouseReport(
            buttonsMask = HidReportDescriptor.BUTTON_LEFT or HidReportDescriptor.BUTTON_RIGHT or 0xF0,
            dx = 200,
            dy = -200,
            wheel = -130,
            hWheel = 150
        )
        assertEquals(5, report.size)
        assertEquals(0x03.toByte(), report[0])
        assertEquals(127.toByte(), report[1])
        assertEquals((-127).toByte(), report[2])
        assertEquals((-127).toByte(), report[3])
        assertEquals(127.toByte(), report[4])
    }

    @Test
    fun buildKeyboardReport_formatsEightByteBootPayload() {
        val report = HidReportDescriptor.buildKeyboardReport(
            modifier = HidReportDescriptor.MODIFIER_LEFT_SHIFT,
            keyCode = HidReportDescriptor.KEY_F5
        )
        assertArrayEquals(
            byteArrayOf(0x02, 0x00, 0x3E, 0x00, 0x00, 0x00, 0x00, 0x00),
            report
        )
    }
}
