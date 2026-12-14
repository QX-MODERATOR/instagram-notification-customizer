package com.qx.dmsounds

import com.qx.dmsounds.conversations.ChatScreenParser
import com.qx.dmsounds.conversations.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Geometry taken from a real Instagram chat layout dump (1080 px wide, 2.8 density); texts are made up. */
class ChatScreenParserTest {
    private val list = intArrayOf(0, 233, 1080, 2182)
    private val pinned = intArrayOf(0, 233, 1080, 403)
    private fun t(text: String, l: Int, top: Int, r: Int, b: Int) = ScreenText(text, null, l, top, r, b)

    private val texts = listOf(
        t("Pinned msg text", 237, 237, 470, 304), // under the pinned banner
        t("hey!", 158, 355, 308, 488),            // theirs
        t("❤", 189, 494, 240, 545),               // reaction under a bubble
        t("15:19", 23, 613, 1057, 652),           // centred time line
        t("hi", 921, 709, 1057, 842),             // mine
        t("how are you", 158, 876, 374, 1009),    // theirs
        t("a much longer reply from me here", 297, 1711, 1057, 1875), // mine, wide
        t("Oh", 158, 1909, 286, 2019),            // theirs, short bubble
    )

    @Test fun readsBothSidesInOrderAndDropsNoise() {
        val chat = ChatScreenParser.parse("Alex", texts, list, 1080, minBubbleHeight = 84, excluded = listOf(pinned))!!
        assertEquals("Alex", chat.title)
        assertEquals(
            listOf(false to "hey!", true to "hi", false to "how are you", true to "a much longer reply from me here", false to "Oh"),
            chat.messages.map { it.fromMe to it.text },
        )
    }

    @Test fun noTitleMeansNotAChat() {
        assertNull(ChatScreenParser.parse(null, texts, list, 1080, 84))
    }
}

class ChatScreenMediaTest {
    private val list = intArrayOf(0, 233, 1080, 2182)
    private fun media(desc: String, l: Int, top: Int, r: Int, b: Int) =
        com.qx.dmsounds.conversations.ScreenText("", null, l, top, r, b, description = desc)

    @Test fun recognisesMediaKindsAndSkipsViewOnce() {
        val nodes = listOf(
            media("Photo", 158, 300, 600, 900),
            media("Voice message, 0:12", 600, 950, 1057, 1080),
            media("Video", 600, 1100, 1057, 1600),
            media("View once photo", 158, 1650, 500, 1800),
            com.qx.dmsounds.conversations.ScreenText("caption", null, 200, 800, 500, 890), // drawn on the photo
        )
        val chat = com.qx.dmsounds.conversations.ChatScreenParser.parse("Alex", nodes, list, 1080, 84)!!
        assertEquals(
            listOf(
                false to com.qx.dmsounds.storage.MessageKind.PHOTO,
                true to com.qx.dmsounds.storage.MessageKind.VOICE,
                true to com.qx.dmsounds.storage.MessageKind.VIDEO,
            ),
            chat.messages.map { it.fromMe to it.kind },
        )
        assertEquals("🎤 Voice message · 0:12", chat.messages[1].text)
    }
}
