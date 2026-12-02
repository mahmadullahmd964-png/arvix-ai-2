package com.arvix.app

enum class Lang(val label: String, val tag: String, val installHint: String) {
    EN("English", "en-US", "Settings > System > Languages > Text-to-speech > Google Speech Services > Install voice data > English"),
    BN("বাংলা", "bn-IN", "Settings > System > Languages > Text-to-speech > Google Speech Services > Install voice data > Bengali"),
    HI("हिन्दी", "hi-IN", "Settings > System > Languages > Text-to-speech > Google Speech Services > Install voice data > Hindi")
}

/** Detects language by script. Mixed text (Bengali+English) -> the non-Latin script wins if present. */
fun detectLang(text: String): Lang {
    var bn = 0; var hi = 0
    text.forEach { c -> if (c in '\u0980'..'\u09FF') bn++ else if (c in '\u0900'..'\u097F') hi++ }
    return when { bn == 0 && hi == 0 -> Lang.EN; bn >= hi -> Lang.BN; else -> Lang.HI }
}

sealed class Cmd {
    data class OpenApp(val pkg: String) : Cmd()
    data class Call(val name: String) : Cmd()
    data class WhatsApp(val name: String, val message: String) : Cmd()
    object Flashlight : Cmd()
    object Battery : Cmd()
    data class Search(val q: String) : Cmd()
    data class Ask(val text: String) : Cmd()
}

object CommandParser {
    private val wake = listOf("hey arvix", "arvix", "আরভিক্স", "आरविक्स")
    private val openWords = listOf("open", "launch", "খোলো", "খুলো", "খুলুন", "खोलो", "खोलिए", "खोल")
    private val callWords = listOf("call", "ফোন", "কল", "फोन", "फ़ोन", "कॉल")
    private val noise = listOf("করো", "কর", "করুন", "करो", "करिए", "कर", "please", "to", "को", "কে", "মাকে")
    private val apps = mapOf(
        "com.whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "व्हाट्सऐप", "व्हाट्सएप", "वॉट्सऐप"),
        "com.google.android.youtube" to listOf("youtube", "ইউটিউব", "यूट्यूब"),
        "com.instagram.android" to listOf("instagram", "ইনস্টাগ্রাম", "इंस्टाग्राम"),
        "com.facebook.katana" to listOf("facebook", "ফেসবুক", "फेसबुक"),
        "com.android.chrome" to listOf("chrome", "ক্রোম", "क्रोम"),
        "com.google.android.apps.maps" to listOf("maps", "ম্যাপ", "मैप"),
        "com.google.android.gm" to listOf("gmail", "জিমেইল", "जीमेल"),
        "camera" to listOf("camera", "ক্যামেরা", "कैमरा"))
    private val flash = listOf("flashlight", "torch", "ফ্ল্যাশলাইট", "টর্চ", "फ्लैशलाइट", "टॉर्च")
    private val battery = listOf("battery", "ব্যাটারি", "बैटरी")

    fun clean(t: String): String {
        var s = t.trim().lowercase().trimEnd('.', '।', '?', '!')
        wake.forEach { s = s.removePrefix(it).trimStart(',', ' ') }
        return s
    }
    private fun has(s: String, l: List<String>) = l.any { s.contains(it) }

    fun parse(raw: String): Cmd {
        val s = clean(raw)
        if (has(s, flash)) return Cmd.Flashlight
        if (has(s, battery)) return Cmd.Battery
        if (s.startsWith("tell ")) {
            val rest = s.removePrefix("tell ").trim()
            return Cmd.WhatsApp(rest.substringBefore(" "), rest.substringAfter(" ", ""))
        }
        if (s.contains("message") && s.contains("to ")) return Cmd.WhatsApp(s.substringAfter("to ").trim().substringBefore(" "), "")
        if (has(s, callWords) && !has(s, openWords)) {
            val words = s.split(" ").filter { w -> w.isNotBlank() && w !in callWords && w !in noise }
            val name = words.joinToString(" ").removeSuffix("কে").trim()
            if (name.isNotBlank()) return Cmd.Call(name)
        }
        if (has(s, openWords)) apps.entries.firstOrNull { has(s, it.value) }?.let { return Cmd.OpenApp(it.key) }
        if (s.startsWith("search for ")) return Cmd.Search(s.removePrefix("search for "))
        return Cmd.Ask(raw)
    }

    /** Names a contact might be saved under, across scripts (Bengali "মাকে" = "মা" + case ending). */
    fun aliases(name: String): List<String> {
        val groups = listOf(
            listOf("mom", "mum", "mummy", "maa", "mother", "মা", "মাকে", "মম্মী", "মামনি", "मम्मी", "माँ", "मां", "मॉम"),
            listOf("dad", "papa", "father", "বাবা", "বাবাকে", "पापा", "पिता"))
        return groups.firstOrNull { name in it } ?: listOf(name)
    }
}
