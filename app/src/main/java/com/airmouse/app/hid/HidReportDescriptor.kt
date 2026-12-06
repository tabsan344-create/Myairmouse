package com.airmouse.app.hid

object HidReportDescriptor {

    const val REPORT_ID_MOUSE: Int = 0x01
    const val REPORT_ID_KEYBOARD: Int = 0x02

    const val BUTTON_LEFT: Int = 0x01
    const val BUTTON_RIGHT: Int = 0x02
    const val BUTTON_MIDDLE: Int = 0x04

    const val MODIFIER_NONE: Byte = 0x00
    const val MODIFIER_LEFT_CTRL: Byte = 0x01
    const val MODIFIER_LEFT_SHIFT: Byte = 0x02
    const val MODIFIER_LEFT_ALT: Byte = 0x04

    const val KEY_B: Byte = 0x05
    const val KEY_L: Byte = 0x0F
    const val KEY_W: Byte = 0x1A
    const val KEY_ESCAPE: Byte = 0x29
    const val KEY_PERIOD: Byte = 0x37
    const val KEY_F5: Byte = 0x3E
    const val KEY_PAGE_UP: Byte = 0x4B
    const val KEY_PAGE_DOWN: Byte = 0x4E
    const val KEY_RIGHT_ARROW: Byte = 0x4F
    const val KEY_LEFT_ARROW: Byte = 0x50

    val EMPTY_MOUSE_REPORT: ByteArray = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00)
    val EMPTY_KEYBOARD_REPORT: ByteArray = ByteArray(8)

    val DESCRIPTOR: ByteArray = byteArrayOf(
        // Collection 1: Standard Mouse (Report ID = 1)
        0x05.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x02.toByte(),
        0xA1.toByte(), 0x01.toByte(),
        0x85.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x01.toByte(),
        0xA1.toByte(), 0x00.toByte(),

        0x05.toByte(), 0x09.toByte(),
        0x19.toByte(), 0x01.toByte(),
        0x29.toByte(), 0x03.toByte(),
        0x15.toByte(), 0x00.toByte(),
        0x25.toByte(), 0x01.toByte(),
        0x95.toByte(), 0x03.toByte(),
        0x75.toByte(), 0x01.toByte(),
        0x81.toByte(), 0x02.toByte(),
        0x95.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x05.toByte(),
        0x81.toByte(), 0x03.toByte(),

        0x05.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x30.toByte(),
        0x09.toByte(), 0x31.toByte(),
        0x09.toByte(), 0x38.toByte(),
        0x15.toByte(), 0x81.toByte(),
        0x25.toByte(), 0x7F.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x95.toByte(), 0x03.toByte(),
        0x81.toByte(), 0x06.toByte(),

        // Horizontal scroll wheel: Usage Page (Consumer 0x0C), Usage (AC Pan 0x0238)
        0x05.toByte(), 0x0C.toByte(),
        0x0A.toByte(), 0x38.toByte(), 0x02.toByte(),
        0x15.toByte(), 0x81.toByte(),
        0x25.toByte(), 0x7F.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x95.toByte(), 0x01.toByte(),
        0x81.toByte(), 0x06.toByte(),

        0xC0.toByte(),
        0xC0.toByte(),

        // Collection 2: Standard Keyboard (Report ID = 2)
        0x05.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x06.toByte(),
        0xA1.toByte(), 0x01.toByte(),
        0x85.toByte(), 0x02.toByte(),

        0x05.toByte(), 0x07.toByte(),
        0x19.toByte(), 0xE0.toByte(),
        0x29.toByte(), 0xE7.toByte(),
        0x15.toByte(), 0x00.toByte(),
        0x25.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x01.toByte(),
        0x95.toByte(), 0x08.toByte(),
        0x81.toByte(), 0x02.toByte(),

        0x95.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x81.toByte(), 0x03.toByte(),

        0x95.toByte(), 0x05.toByte(),
        0x75.toByte(), 0x01.toByte(),
        0x05.toByte(), 0x08.toByte(),
        0x19.toByte(), 0x01.toByte(),
        0x29.toByte(), 0x05.toByte(),
        0x91.toByte(), 0x02.toByte(),
        0x95.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x03.toByte(),
        0x91.toByte(), 0x03.toByte(),

        0x95.toByte(), 0x06.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x15.toByte(), 0x00.toByte(),
        0x25.toByte(), 0x65.toByte(),
        0x05.toByte(), 0x07.toByte(),
        0x19.toByte(), 0x00.toByte(),
        0x29.toByte(), 0x65.toByte(),
        0x81.toByte(), 0x00.toByte(),

        0xC0.toByte()
    )

    val MOUSE_ONLY_DESCRIPTOR: ByteArray = byteArrayOf(
        // Single Collection: Standard Mouse (Report ID = 1)
        0x05.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x02.toByte(),
        0xA1.toByte(), 0x01.toByte(),
        0x85.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x01.toByte(),
        0xA1.toByte(), 0x00.toByte(),

        0x05.toByte(), 0x09.toByte(),
        0x19.toByte(), 0x01.toByte(),
        0x29.toByte(), 0x03.toByte(),
        0x15.toByte(), 0x00.toByte(),
        0x25.toByte(), 0x01.toByte(),
        0x95.toByte(), 0x03.toByte(),
        0x75.toByte(), 0x01.toByte(),
        0x81.toByte(), 0x02.toByte(),
        0x95.toByte(), 0x01.toByte(),
        0x75.toByte(), 0x05.toByte(),
        0x81.toByte(), 0x03.toByte(),

        0x05.toByte(), 0x01.toByte(),
        0x09.toByte(), 0x30.toByte(),
        0x09.toByte(), 0x31.toByte(),
        0x09.toByte(), 0x38.toByte(),
        0x15.toByte(), 0x81.toByte(),
        0x25.toByte(), 0x7F.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x95.toByte(), 0x03.toByte(),
        0x81.toByte(), 0x06.toByte(),

        // Horizontal scroll wheel: Usage Page (Consumer 0x0C), Usage (AC Pan 0x0238)
        0x05.toByte(), 0x0C.toByte(),
        0x0A.toByte(), 0x38.toByte(), 0x02.toByte(),
        0x15.toByte(), 0x81.toByte(),
        0x25.toByte(), 0x7F.toByte(),
        0x75.toByte(), 0x08.toByte(),
        0x95.toByte(), 0x01.toByte(),
        0x81.toByte(), 0x06.toByte(),

        0xC0.toByte(),
        0xC0.toByte()
    )

    fun buildMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheel: Int,
        hWheel: Int = 0
    ): ByteArray {
        val clampedButtons = (buttonsMask and 0x07).toByte()
        val clampedDx = dx.coerceIn(-127, 127).toByte()
        val clampedDy = dy.coerceIn(-127, 127).toByte()
        val clampedWheel = wheel.coerceIn(-127, 127).toByte()
        val clampedHWheel = hWheel.coerceIn(-127, 127).toByte()
        return byteArrayOf(clampedButtons, clampedDx, clampedDy, clampedWheel, clampedHWheel)
    }

    fun buildKeyboardReport(
        modifier: Byte = MODIFIER_NONE,
        keyCode: Byte = 0x00
    ): ByteArray {
        return byteArrayOf(
            modifier,
            0x00,
            keyCode,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00
        )
    }
}
