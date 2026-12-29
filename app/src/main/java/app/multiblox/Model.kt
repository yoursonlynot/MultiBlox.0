package app.multiblox

data class Instance(
    val id: String, val name: String, val device: String = "", val username: String = "",
    val userId: Long = 0, val group: String = "", val notes: String = "",
    val favorite: Boolean = false, val lastUsed: Long = 0,
    val expires: String = "",
)

fun validUsername(s: String) = s.length in 3..20 &&
    s.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_' } &&
    s.count { it == '_' } <= 1 && !s.startsWith('_') && !s.endsWith('_')

private fun same(a: String, b: String) = a.isNotBlank() && a.equals(b, true)

private fun date(s: String) = runCatching { java.time.LocalDate.parse(s) }.getOrNull()

fun expiryText(expires: String, today: java.time.LocalDate): String? {
    val days = (date(expires) ?: return null).toEpochDay() - today.toEpochDay()
    return when { days < 0 -> "Expired"; days == 0L -> "Expires today"; days == 1L -> "1 day left"; else -> "$days days left" }
}

/** Returns why this entry cannot be saved, or null. */
fun problem(x: Instance, all: List<Instance>): String? {
    val others = all.filter { it.id != x.id }
    return when {
        x.name.isBlank() -> "Enter an instance name."
        x.expires.isNotEmpty() && date(x.expires) == null -> "Enter the expiry date as YYYY-MM-DD."
        x.username.isNotEmpty() && !validUsername(x.username) -> "That username is not valid."
        others.any { same(it.device, x.device) } -> "That Redfinger device is already assigned."
        others.any { same(it.username, x.username) } -> "That username is already on another instance."
        else -> null
    }
}

fun visible(all: List<Instance>, query: String, group: String?, recent: Boolean): List<Instance> {
    val order = if (recent) compareByDescending<Instance> { it.lastUsed } else compareBy { it.name.lowercase() }
    return all.filter { group == null || it.group == group }
        .filter { x -> listOf(x.name, x.device, x.username, x.group, x.notes).any { it.contains(query.trim(), true) } }
        .sortedWith(compareByDescending<Instance> { it.favorite }.then(order))
}
