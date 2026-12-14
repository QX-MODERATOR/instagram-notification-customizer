package com.qx.dmsounds

import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.ConversationMatcher
import com.qx.dmsounds.conversations.IdKind
import com.qx.dmsounds.conversations.Identifier
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.conversations.ParsedNotification
import com.qx.dmsounds.notifications.Deduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchingTest {
    private fun parsed(vararg ids: Identifier) = ParsedNotification(
        packageName = "com.instagram.android", sbnKey = "k", postTime = 0, identifiers = ids.toList(),
        label = null, isDirectMessage = true, isGroup = false, isGroupSummary = false, contentFingerprint = 1,
    )

    private val alex = Conversation(id = "a", displayName = "Alex", matchKeys = listOf("shortcut:123", "name:alex"), soundUri = "content://a")
    private val sara = Conversation(id = "s", displayName = "Sara", matchKeys = listOf("Sara"), soundUri = "content://s")

    @Test fun normalizesKeys() {
        assertEquals("name:sara", MatchKeys.normalize("  Sara "))
        assertEquals("name:sara", MatchKeys.normalize("name:SARA"))
        assertEquals("shortcut:AbC", MatchKeys.normalize("shortcut: AbC"))
        assertEquals("name:foo:bar", MatchKeys.normalize("Foo:Bar")) // unknown prefix = part of a name
    }

    @Test fun matchesByIdOrName() {
        assertEquals(alex, ConversationMatcher.match(listOf(alex, sara), parsed(Identifier(IdKind.SHORTCUT, "123"))))
        assertEquals(sara, ConversationMatcher.match(listOf(alex, sara), parsed(Identifier(IdKind.NAME, "SARA"))))
    }

    @Test fun anyoneElseIsUnmatched() {
        assertNull(ConversationMatcher.match(listOf(alex, sara), parsed(Identifier(IdKind.NAME, "bob"))))
    }

    @Test fun stableIdWinsOverName() {
        // Notification's ID points to Alex even though the shown name is "sara".
        val p = parsed(Identifier(IdKind.SHORTCUT, "123"), Identifier(IdKind.NAME, "sara"))
        assertEquals(alex, ConversationMatcher.match(listOf(sara, alex), p))
    }

    @Test fun disabledRulesAreIgnored() {
        assertNull(ConversationMatcher.match(listOf(sara.copy(enabled = false)), parsed(Identifier(IdKind.NAME, "sara"))))
    }

    @Test fun dedupeSkipsRepostsAndBursts() {
        val d = Deduplicator(cooldownMs = 2000)
        assertTrue(d.shouldFire("a", "key1", 1, now = 0))
        assertFalse("burst within cooldown", d.shouldFire("a", "key1", 2, now = 1500))
        assertFalse("same content re-posted", d.shouldFire("a", "key1", 2, now = 5000))
        assertTrue("new message later", d.shouldFire("a", "key1", 3, now = 9000))
        d.forget("key1")
        assertTrue("same text after dismissal", d.shouldFire("a", "key1", 3, now = 20000))
    }
}
