package app.heartfelt.engine

/** Fake "ciphertext": wrappedDek is the prayer id; ciphertext is "title|body" or "BAD" to simulate tampering. */
val testDecryptor = PrayerDecryptor { dek, ct ->
    if (ct == "BAD") error("auth tag mismatch for $dek")
    val (title, body) = ct.split("|", limit = 2)
    PrayerText(title, body)
}

fun prayer(
    id: String,
    title: String,
    body: String = "body of $title",
    position: Int = 0,
    answered: Boolean = false,
    archived: Boolean = false,
) = CachedPrayer(id, id, "$title|$body", position, answered, archived)

fun List<SessionItem>.spoken() = filterIsInstance<SessionItem.Speak>().map { it.text }

/** Drain a session with next() and return each unit's items. */
fun SpokenSession.drain(): List<List<SessionItem>> = generateSequence { next() }.toList()

fun session(
    cache: SessionCache,
    source: Source = Source.All,
    settings: SessionSettings = SessionSettings(),
    random: kotlin.random.Random = kotlin.random.Random(1),
) = SpokenSessionEngine(testDecryptor, random).open(cache, source, settings)
