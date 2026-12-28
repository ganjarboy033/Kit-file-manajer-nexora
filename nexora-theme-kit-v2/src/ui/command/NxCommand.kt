package com.nexoracloud.app.ui.command

import java.text.Normalizer

sealed interface NxAction {
    data class Set(val key: String, val value: Any?) : NxAction
    data class Say(val text: String) : NxAction
    object Reset : NxAction
    object Random : NxAction
    data class Export(val format: String) : NxAction
    data class Install(val target: String) : NxAction
    /** Permintaan ke UI, mis. name = "pickPhoto" (buka pemilih foto bila belum ada foto). */
    data class Ui(val name: String, val onlyIfMissing: Boolean = false) : NxAction
}

data class NxParse(val actions: List<NxAction>, val errors: List<String>) {
    val ok: Boolean get() = errors.isEmpty()
}

/**
 * Parser perintah slash, setara parser JavaScript (js/nexora.js). Contoh yang dipahami:
 *   /theme kosmik dark   /material tab you   /3d tab   /kosmik   /galaxy-night   /loader ig ring
 *   /accent #ff4081      /alpha 40%          /theme cute /tab island   (beberapa perintah sekaligus)
 */
object NxCommand {
    private val NOISE = setOf("pake", "pakai", "gaya", "style", "ke", "jadi", "ganti", "set", "use", "apply", "ubah", "tipe", "type", "dengan", "yang", "bottom", "untuk", "the", "a")
    private val MODE_WORDS = mapOf("dark" to "dark", "gelap" to "dark", "malam" to "dark", "light" to "light", "terang" to "light", "siang" to "light", "system" to "system", "sistem" to "system")
    private val DOMAINS = listOf("theme", "mode", "glass", "surface", "tab", "corner", "bg", "loader", "lottie", "motion", "target", "density", "font")

    private val WS = Regex("\\s+")
    private val NON_ALNUM = Regex("[^a-z0-9]+")
    private val MARKS = Regex("\\p{M}+")

    fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase().replace(NON_ALNUM, " ").trim()
    private fun toks(s: String): List<String> = norm(s).let { if (it.isEmpty()) emptyList() else it.split(' ') }
    private fun squash(s: String): String = norm(s).replace(" ", "")

    private class Entry(val item: NxItem, val set: kotlin.collections.Set<String>, val keys: List<String>)
    private class Res(val item: NxItem?, val ambiguous: List<NxItem>, val score: Int)

    private val index: Map<String, List<Entry>> by lazy {
        NxRegistry.items.mapValues { (_, list) ->
            list.map { it ->
                val set = mutableSetOf<String>()
                val keys = mutableListOf<String>()
                (listOf(it.id, it.label) + it.aliases).forEach { a -> keys += squash(a); set += toks(a) }
                Entry(it, set, keys)
            }
        }
    }

    private fun score(e: Entry, q: List<String>): Int {
        val qs = q.joinToString("")
        if (qs in e.keys) return 100
        if (q.all { it in e.set }) return 70 + minOf(20, q.size * 5)
        if (q.all { t -> t.length >= 3 && e.set.any { k -> k.startsWith(t) } }) return 40
        return 0
    }

    private fun resolve(domain: String, q: List<String>): Res? {
        if (q.isEmpty()) return null
        var best = mutableListOf<NxItem>()
        var top = 0
        for (e in index[domain].orEmpty()) {
            val s = score(e, q)
            if (s > top) { top = s; best = mutableListOf(e.item) } else if (s == top && s > 0) best.add(e.item)
        }
        if (top == 0) return null
        return if (best.size > 1) Res(null, best, top) else Res(best[0], emptyList(), top)
    }

    private fun domainOf(token: String): String? {
        for ((name, d) in NxRegistry.domains) {
            if (name == token) return name
            if (d.aliases.any { norm(it) == token }) return name
        }
        return null
    }

    private fun packBy(q: List<String>): NxPack? {
        val qs = q.joinToString("")
        return NxRegistry.packs.firstOrNull { p -> (listOf(squash(p.id), squash(p.label)) + p.aliases.map { squash(it) }).contains(qs) }
    }

    private fun toHex(a: String?): String? {
        if (a.isNullOrBlank()) return null
        val m = Regex("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$").find(a.trim())
        if (m != null) {
            var h = m.groupValues[1]
            if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
            return "#" + h.uppercase()
        }
        return NxRegistry.namedColors[norm(a)]
    }

    private fun bool(a: String?): Boolean? = when (norm(a ?: "")) {
        "on", "ya", "yes", "true", "1", "nyala", "aktif", "tampil" -> true
        "off", "tidak", "no", "false", "0", "mati", "nonaktif", "sembunyi" -> false
        else -> null
    }

    private fun num(a: String?): Float? = a?.replace(',', '.')?.removeSuffix("%")?.trim()?.toFloatOrNull()

    private class Out(val actions: MutableList<NxAction> = mutableListOf(), val errors: MutableList<String> = mutableListOf()) {
        fun set(k: String, v: Any?) { actions += NxAction.Set(k, v) }
        fun err(m: String) { errors += m }
    }

    private fun applyValue(name: String, args: List<String>, o: Out) {
        val a = args.firstOrNull()
        when (name) {
            "accent" -> {
                if (a != null && norm(a) in setOf("off", "reset", "default", "tema")) return o.set("accent", null)
                val hex = toHex(args.joinToString(" ")) ?: toHex(a) ?: return o.err("Warna tidak dikenali: \"${a ?: ""}\". Contoh: /accent #ff4081 atau /accent ungu")
                o.set("accent", hex)
            }
            "radius" -> o.set("radius", (num(a) ?: return o.err("Radius butuh angka 0-48")).coerceIn(0f, 48f).toInt())
            "alpha" -> {
                var v = num(a) ?: return o.err("Alpha butuh angka, contoh: /alpha 0.4 atau /alpha 40%")
                if (a!!.trim().endsWith("%") || v > 1f) v /= 100f
                o.set("alpha", (Math.round(v.coerceIn(0.05f, 0.96f) * 100f) / 100f))
            }
            "grid" -> o.set("grid", (num(a) ?: return o.err("Grid butuh angka 2-6")).coerceIn(2f, 6f).toInt())
            "labels" -> o.set("labels", bool(a) ?: return o.err("Pakai on/off, contoh: /labels off"))
            "animbg" -> o.set("animbg", bool(a) ?: return o.err("Pakai on/off, contoh: /animbg off"))
            "dim" -> {
                var d = num(a) ?: return o.err("Dim butuh angka 0-0.9")
                if (d > 1f) d /= 100f
                o.set("dim", d.coerceIn(0f, 0.9f))
            }
            "blur" -> o.set("blur", (num(a) ?: return o.err("Blur butuh angka 0-40")).coerceIn(0f, 40f).toInt())
            "speed" -> o.set("bgSpeed", (num(a) ?: return o.err("Speed butuh angka 30-200")).coerceIn(30f, 200f).toInt())
            "brightness" -> o.set("bgBright", (num(a) ?: return o.err("Brightness butuh angka 20-200")).coerceIn(20f, 200f).toInt())
            "textsize" -> {
                val v = when (norm(a ?: "")) {
                    "small", "kecil" -> "small"; "medium", "sedang" -> "medium"; "large", "besar" -> "large"
                    "normal", "default", "reset" -> null
                    else -> return o.err("Ukuran teks: small | medium | large (atau reset)")
                }
                o.set("textSize", v)
            }
            "engine" -> o.set("engine", norm(a ?: ""))
        }
    }

    private fun setDomain(domain: String, qIn: List<String>, raw: String, o: Out): Boolean {
        var q = qIn
        if (domain == "bg") {
            val url = Regex("(https?://\\S+|data:image/\\S+)", RegexOption.IGNORE_CASE).find(raw)
            if (url != null) { o.set("photoUrl", url.groupValues[1]); return true }
        }
        var modeAct: String? = null
        if (domain == "theme") {
            val rest = mutableListOf<String>()
            q.forEach { t -> val m = MODE_WORDS[t]; if (m != null) modeAct = m else rest += t }
            q = rest
            if (q.isEmpty() && modeAct != null) { o.set("mode", modeAct); return true }
        }
        val r = resolve(domain, q) ?: return false
        if (r.ambiguous.isNotEmpty()) {
            o.err("Ambigu untuk $domain: ${r.ambiguous.joinToString(", ") { it.id }}. Tulis lebih spesifik.")
            return true
        }
        o.set(domain, r.item!!.id)
        modeAct?.let { o.set("mode", it) }
        if (domain == "bg" && r.item.id == "photo") o.actions += NxAction.Ui("pickPhoto", onlyIfMissing = true)
        return true
    }

    private fun applyPack(p: NxPack, o: Out) {
        p.settings.forEach { (k, v) ->
            if (k == "alpha" || k == "bgBright" || k == "bgSpeed") o.set(k, v.toFloat()) else o.set(k, v)
        }
        if (p.settings["bg"] == "photo") o.actions += NxAction.Ui("pickPhoto", onlyIfMissing = true)
        o.actions += NxAction.Say("Paket \"${p.label}\" diterapkan.")
    }

    fun listText(domainTokens: List<String>): String {
        val d = domainTokens.firstOrNull()?.let { domainOf(it) }
        fun line(domain: String): String {
            val l = NxRegistry.items[domain].orEmpty()
            return "/$domain (${l.size}): " + l.joinToString(", ") { it.id }
        }
        if (d != null) return line(d)
        if (domainTokens.firstOrNull()?.let { norm(it) } == "pack") return "Paket: " + NxRegistry.packs.joinToString("  ") { "/" + it.id }
        return (DOMAINS.map { line(it) } + ("Paket: " + NxRegistry.packs.joinToString("  ") { "/" + it.id })).joinToString("\n")
    }

    fun helpText(): String = listOf(
        "Perintah Nexora:",
        "/theme kosmik dark   /surface 3d   /tab material you   /corner pill   /bg galaxy   /loader ig ring   /glass deep",
        "Bentuk bebas: /material tab you   /3d tab   /kosmik   /galaxy-night   /mori   (beberapa sekaligus: /theme cute /tab island)",
        "/accent #ff4081  /radius 28  /alpha 40%  /grid 4  /labels off  /dim 0.3  /blur 12  /speed 100  /brightness 150  /textsize medium",
        "/pack <nama>  /list [domain]  /random  /reset  /export json|css|kotlin  /install native|css|css-first|semi",
    ).joinToString("\n")

    private fun one(part: String, o: Out) {
        val body = part.trimStart('/').trim()
        val rawArgs = body.split(WS).filter { it.isNotEmpty() }
        val tk = toks(body)
        if (tk.isEmpty()) { o.actions += NxAction.Say(helpText()); return }
        val head = tk[0]
        val rest = tk.drop(1)

        when (head) {
            "help", "bantuan", "tolong" -> { o.actions += NxAction.Say(helpText()); return }
            "list", "daftar", "ls" -> { o.actions += NxAction.Say(listText(rest)); return }
            "reset" -> { o.actions += NxAction.Reset; return }
            "random", "acak" -> { o.actions += NxAction.Random; return }
            "export", "ekspor" -> { o.actions += NxAction.Export(rest.firstOrNull() ?: "json"); return }
            "install", "instal", "pasang" -> {
                val item = resolve("target", rest.filter { it !in NOISE })?.item
                    ?: return o.err("Target instal: native | css | css-first | semi. Contoh: /install native")
                o.actions += NxAction.Install(item.id); return
            }
            "pack", "paket" -> {
                val p = packBy(rest.filter { it !in NOISE }) ?: return o.err("Paket tidak ketemu. /list pack")
                applyPack(p, o); return
            }
        }
        NxRegistry.valueCommands.entries.firstOrNull { (name, aliases) -> name == head || aliases.any { norm(it) == head } }?.let {
            applyValue(it.key, rawArgs.drop(1), o); return
        }

        var failed: String? = null
        val d0 = domainOf(head)
        if (d0 != null) {
            val q0 = rest.filter { it !in NOISE }
            if (q0.isEmpty()) { o.actions += NxAction.Say(listText(listOf(d0))); return }
            if (setDomain(d0, q0, body, o)) return
            failed = "Tidak ketemu \"${rest.joinToString(" ")}\" untuk $d0. Coba /list $d0"
        }

        for (i in tk.indices) {
            val d = domainOf(tk[i]) ?: continue
            val q = tk.filterIndexed { idx, t -> idx != i && t !in NOISE }
            if (q.isEmpty()) continue
            val probe = Out()
            if (setDomain(d, q, body, probe) && probe.errors.isEmpty()) { o.actions += probe.actions; return }
        }

        val qa = tk.filter { it !in NOISE }
        packBy(qa)?.let { applyPack(it, o); return }
        val th = Out()
        if (setDomain("theme", qa, body, th) && th.errors.isEmpty()) { o.actions += th.actions; return }

        class Hit(val dom: String, val item: NxItem, val score: Int)
        val hits = NxRegistry.domains.keys.filter { it != "theme" }.mapNotNull { dom ->
            val r = resolve(dom, qa)
            if (r != null && r.item != null && r.score >= 70) Hit(dom, r.item, r.score) else null
        }.sortedByDescending { it.score }
        if (hits.size == 1 || (hits.size > 1 && hits[0].score > hits[1].score)) { o.set(hits[0].dom, hits[0].item.id); return }
        if (hits.size > 1) return o.err("\"$body\" cocok di beberapa jenis: ${hits.joinToString(" , ") { "/${it.dom} ${it.item.id}" }}. Pilih salah satu.")
        o.err(failed ?: "Perintah tidak dikenali: /$body. Ketik /help")
    }

    fun parse(input: String): NxParse {
        val raw = input.trim()
        if (raw.isEmpty()) return NxParse(emptyList(), listOf("Perintah kosong. Ketik /help"))
        val o = Out()
        raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            line.split(Regex("\\s+(?=/)")).filter { it.isNotBlank() }.forEach { one(it, o) }
        }
        return NxParse(o.actions, o.errors)
    }
}
