package com.qx.dmsounds.conversations

object ConversationMatcher {
    /**
     * Returns the enabled rule that matches [parsed], or null for "normal behaviour".
     * Identifiers are tried in the parser's order (stable IDs first, name last), so a rule
     * matched by conversation ID wins over another rule matched only by name.
     */
    fun match(rules: List<Conversation>, parsed: ParsedNotification): Conversation? {
        val active = rules.filter { it.enabled }
        if (active.isEmpty()) return null
        for (key in parsed.identifierKeys) {
            active.firstOrNull { rule -> rule.matchKeys.any { MatchKeys.normalize(it) == key } }
                ?.let { return it }
        }
        return null
    }
}
