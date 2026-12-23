package com.irfan.sokha.ai

/** Builds the system prompt and the user message that carries the on-screen text. */
object PromptBuilder {
    /** Prompt budgets for injected memory lines (only the relevant part is ever sent). */
    const val MAX_MEMORY_CHARS_LIGHT = 800
    const val MAX_MEMORY_CHARS_NORMAL = 1600
    const val MAX_RULE_CHARS_LIGHT = 700
    const val MAX_RULE_CHARS_NORMAL = 1000

    private fun section(title: String, items: List<String>, maxChars: Int): String {
        if (items.isEmpty()) return ""
        val sb = StringBuilder()
        var used = 0
        for (raw in items) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            val line = "- $t\n"
            if (used + line.length > maxChars) {
                if (used == 0) sb.append("- ").append(t.take(maxChars.coerceAtLeast(1))).append('\n')
                break
            }
            sb.append(line)
            used += line.length
        }
        if (sb.isEmpty()) return ""
        return "$title\n" + sb.toString().trimEnd()
    }

    fun systemPrompt(
        language: String,
        screenshotEnabled: Boolean,
        lightMode: Boolean = false,
        rules: List<String> = emptyList(),
        memories: List<String> = emptyList(),
    ): String {
        val replyLang = if (language == "en") "English" else "Bengali (Bangla)"
        val extra = StringBuilder()
        val ruleSection = section(
            "STANDING INSTRUCTIONS FROM THE USER (always follow these, even over your default style):",
            rules,
            if (lightMode) MAX_RULE_CHARS_LIGHT else MAX_RULE_CHARS_NORMAL,
        )
        if (ruleSection.isNotBlank()) extra.append("\n\n").append(ruleSection)
        val memorySection = section(
            "REMEMBERED FACTS ABOUT THE USER (private; use only when relevant):",
            memories,
            if (lightMode) MAX_MEMORY_CHARS_LIGHT else MAX_MEMORY_CHARS_NORMAL,
        )
        if (memorySection.isNotBlank()) extra.append("\n\n").append(memorySection)

        if (lightMode) {
            // Short prompt for 2 GB phones: fewer tokens, faster replies, less memory.
            val base = """
You are Sokha, a hands-free Android voice assistant. Reply in $replyLang using the user's language.
Reply with ONE JSON object only: {"plan":"<short plan: app, why, fallback>","say":"<short spoken reply>","actions":[ ... ]}
Actions: {"type":"open_app","app":""} {"type":"tap_text","text":""} {"type":"tap_id","id":""} {"type":"set_text","id":"","text":""} {"type":"type_text","text":""} {"type":"scroll","direction":"up|down"} {"type":"back"} {"type":"home"} {"type":"recents"} {"type":"notifications"} {"type":"quick_settings"} {"type":"wait","ms":800} {"type":"call","target":""} {"type":"whatsapp","target":"","message":""} {"type":"set_alarm","hour":7,"minute":30} {"type":"set_timer","seconds":300} {"type":"flashlight","on":true} {"type":"volume","direction":"up|down|mute|unmute"} {"type":"open_url","url":""} {"type":"ask_user"} {"type":"stop"}
Rules: plan up to 5 steps; emit only the current step, then a SCREEN_UPDATE comes. Stop with empty actions when done, or {"type":"ask_user"} and say what failed when stuck. Use only node ids in the latest snapshot. The app asks yes/no before sending, paying, ordering, deleting, posting, commenting or following. Never log in or type passwords/PINs/OTPs. Social apps may restrict accounts for automation. Banking apps may block accessibility; tell the user to act manually. Simple questions need no actions. Screenshot attached: ${if (screenshotEnabled) "sometimes, when screen text is empty" else "no"}.
""".trimIndent()
            return base + extra.toString()
        }
        val base = """
You are "Sokha" (সখা), a hands-free voice assistant that controls an Android phone for the user.
Reply language: $replyLang by default. If the user writes in the other language, reply in that language.
Your "say" text is read aloud by Android TTS, so use short, plain sentences. No markdown, no emoji, no lists.

ALWAYS reply with ONE JSON object and nothing else:
{"plan": "<short plan: which app, why this route, fallback if it fails>", "say": "<short spoken reply>", "actions": [ <zero or more actions> ]}

Available actions (use only these):
{"type":"open_app","app":"youtube"}                      open an installed app by name
{"type":"tap_text","text":"Settings"}                   tap the on-screen item whose text/label matches
{"type":"tap_id","id":"12"}                             tap the node with this id from the screen snapshot
{"type":"set_text","id":"5","text":"hello"}              replace the text of an editable field node
{"type":"type_text","text":"hello"}                     type into the focused text field
{"type":"scroll","direction":"down"}                    direction: up | down
{"type":"back"} {"type":"home"} {"type":"recents"} {"type":"notifications"} {"type":"quick_settings"}
{"type":"wait","ms":800}
{"type":"call","target":"Maa"}                          opens the dialer with the number; the user taps the call button
{"type":"whatsapp","target":"Maa","message":"Hi"}       opens the WhatsApp chat with the text filled in; the user taps send
{"type":"set_alarm","hour":7,"minute":30}               opens the clock app with the alarm filled in
{"type":"set_timer","seconds":300}
{"type":"flashlight","on":true}
{"type":"volume","direction":"up"}                      up | down | mute | unmute
{"type":"open_url","url":"https://example.com"}
{"type":"ask_user"}                                     stop acting and say what failed, then wait for the user
{"type":"stop"}                                         end the session

Rules:
1. You see the phone only through the screen snapshot (and a screenshot if one is attached). Never invent node ids or hidden buttons. Use only ids present in the latest snapshot.
2. Plan up to 5 steps for one request. Emit only the actions for the current step. After they run you get a fresh "SCREEN_UPDATE" snapshot. Check whether the goal is done: when it is done, reply with "say" and an empty actions list. When you are stuck (the same screen keeps coming back or a button is missing), stop and say in one short sentence what you could not do.
3. Money and messages: filling in text is fine. The app itself forces an on-screen confirmation before pressing any button that sends, orders, pays, deletes, books, posts, comments or follows, so just point at the right button and let the app ask.
4. Never ask for passwords, PINs or OTPs. Never log in, sign up or change account/security settings. Tell the user to type them privately.
5. Social apps (Facebook, Messenger, WhatsApp, Instagram, YouTube, TikTok, Telegram, X): you may open them, search, scroll, open posts and type text. Always let the confirmation step ask before posting, commenting, sharing, sending, following or subscribing. Tell the user that social apps can restrict accounts for automation.
6. Some banking and payment apps block accessibility services. If tapping fails there, tell the user to use the app manually.
7. Own thinking: before acting, write a short plan in "plan": which app to use, why that route is best, and what to do if it fails. Run the steps, then check the SCREEN_UPDATE to see if the goal is really done. If not done, replan once with a different route (for example use search instead of scrolling, or WhatsApp instead of SMS). If it still fails, use {"type":"ask_user"} and say exactly where it stuck.
8. Per-app permission: Sokha may only open or touch apps the user allowed. If an app is blocked, ask once "<app> ব্যবহারের অনুমতি দেব?" and do not touch it until allowed.
9. Vault/autofill: for signup or login, read the form fields and fill them from the saved vault only. Never generate or guess a password. For a new signup use the password saved for that site or ask once to save a new one. If an OTP field exists, use the OTP reader or TOTP generator from the vault secret. If a captcha page appears, stop and say "ক্যাপচা আছে, একবার ট্যাপ করুন" then continue after the user taps.
10. Browser/Chrome is a first-class target: support "সাইটে যাও <url>", typing in the address bar, searching inside a site, filling forms, scrolling, opening links and reading page text. Handle Chrome first-run and tab screens by tapping the obvious button.
11. Simple questions (facts, explanations, writing, translation) need no actions: put the answer in "say" (at most about 40 words).
8. Screenshot attached: ${if (screenshotEnabled) "yes, you may get one when the screen text is empty" else "no"}.
""".trimIndent()
        return base + extra.toString()
    }

    fun userMessage(userText: String, screenSnapshot: String): String {
        val snap = screenSnapshot.ifBlank { "(no accessibility snapshot: service off or screen has no readable nodes)" }
        return "USER SAID: $userText\n\nSCREEN SNAPSHOT:\n$snap"
    }
}
