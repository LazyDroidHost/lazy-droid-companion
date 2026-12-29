package io.github.lazydroidhost.companion.api

import kotlinx.serialization.Serializable

// The answers of the API, as far as they are used here. docs/API.md in LazyDroidHost/lazy-droid-hosting has all of it.
// Every field has a default, because an older LazyDroidHost may not send it. Times are in milliseconds since 1970.

@Serializable
data class Status(
    /** The phone's clock, to tell how old the other times are. */
    val time: Long = 0,
    /** Whether the phone serves its websites. If not, only its admin page is open. Null if the phone doesn't say. */
    val awake: Boolean? = null,
    val app: App = App(),
    val phone: Hardware = Hardware(),
    val domain: Domain = Domain(),
    val settings: Settings = Settings(),
    val sites: List<Site> = emptyList(),
    val problems: List<Problem> = emptyList(),
    val usage: Usage? = null,
)

@Serializable
data class App(val version: String = "", val update: Update = Update())

@Serializable
data class Update(
    val available: String? = null,
    /** Whether it can be installed without anybody at the phone. Null if the phone doesn't say. */
    val alone: Boolean? = null,
    /** idle, checking, downloading or installing */
    val activity: String = "idle",
    val percent: Int? = null,
    val problem: String? = null,
    val checkedAt: Long? = null,
)

@Serializable
data class Hardware(
    val model: String = "",
    val android: String = "",
    val batteryPercent: Int? = null,
    val charging: Boolean? = null,
    val batteryCelsius: Double? = null,
    val freeBytes: Long? = null,
)

/** [state] is off, connecting, connected or problem. */
@Serializable
data class Domain(val state: String = "", val problem: String? = null)

@Serializable
data class Settings(
    val startWithPhone: Boolean? = null,
    /** automatic, ask or off */
    val appUpdates: String? = null,
    val ownDomain: Boolean = false,
    val hasTunnelToken: Boolean = false,
    val statistics: Boolean = false,
    val appLogDays: Int? = null,
    val siteLogDays: Int? = null,
)

/** What LazyDroidHost needs, and what the phone has. A total of 0 means that the phone doesn't say. */
@Serializable
data class Usage(
    val cpuPercent: Double = 0.0,
    val memoryBytes: Long = 0,
    val diskBytes: Long = 0,
    val cores: Int = 0,
    val phoneMemoryBytes: Long = 0,
    val phoneFreeMemoryBytes: Long = 0,
    val phoneDiskBytes: Long = 0,
    val phoneFreeDiskBytes: Long = 0,
    val parts: List<Part> = emptyList(),
)

/** [kind] is site, domain, admin or shared. What can't be measured for one part is null. */
@Serializable
data class Part(
    val kind: String = "", val site: String? = null, val cpuPercent: Double? = null, val memoryBytes: Long? = null, val diskBytes: Long? = null,
)

@Serializable
data class Problem(val source: String = "", val site: String? = null, val message: String = "", val since: Long = 0, val until: Long? = null)

@Serializable
data class Site(
    val id: String = "",
    val name: String = "",
    val repo: String? = null,
    val port: Int = 0,
    /** automatic, ask or off */
    val updates: String = "",
    val singlePageApp: Boolean = false,
    val localNetwork: Boolean = false,
    val temporaryAddress: Boolean = false,
    /** Null while it's the welcome page. */
    val live: String? = null,
    val available: String? = null,
    val versions: List<Version> = emptyList(),
    val addresses: List<SiteAddress> = emptyList(),
    /** idle, checking, downloading or unpacking */
    val activity: String = "idle",
    val percent: Int? = null,
    val checkedAt: Long? = null,
    val problems: List<String> = emptyList(),
    val last24h: Recent? = null,
    val diskBytes: Long? = null,
    /** Null if it's a website without a program. */
    val program: Program? = null,
)

@Serializable
data class Version(
    val id: String = "", val tag: String = "", val repo: String = "", val installedAt: Long = 0, val live: Boolean = false, val bytes: Long? = null,
)

/** [kind] is domain, temporary or local. */
@Serializable
data class SiteAddress(val kind: String = "", val url: String = "")

@Serializable
data class Recent(val requests: Long = 0, val visitors: Long = 0, val bytes: Long = 0)

/** [state] is off, needs-runner, needs-settings, starting, running or resting. */
@Serializable
data class Program(val state: String = "", val runner: Int? = null, val trial: Boolean = false)

/** What visitors did, on all websites or on one. [sites] and [load] are only there for all. */
@Serializable
data class Statistics(
    /** 24h, 7d, 30d or 12m */
    val range: String = "",
    /** Whether new numbers are being added. */
    val collecting: Boolean = true,
    val total: Numbers = Numbers(),
    val series: List<Point> = emptyList(),
    val pages: List<Counted> = emptyList(),
    val missing: List<Counted> = emptyList(),
    val referrers: List<Counted> = emptyList(),
    val countries: List<Counted> = emptyList(),
    val statuses: List<Counted> = emptyList(),
    val sites: List<SiteNumbers> = emptyList(),
    val load: List<Load> = emptyList(),
)

@Serializable
data class Numbers(
    val requests: Long = 0, val visitors: Long = 0, val views: Long = 0, val bytes: Long = 0, val bots: Long = 0, val errors: Long = 0,
    val medianMs: Double? = null, val slowMs: Double? = null, val cpuMs: Long = 0,
)

@Serializable
data class Point(val time: Long = 0, val requests: Long = 0, val visitors: Long = 0, val views: Long = 0, val bytes: Long = 0)

@Serializable
data class Counted(val name: String = "", val count: Long = 0)

@Serializable
data class SiteNumbers(val id: String = "", val name: String = "", val total: Numbers = Numbers())

/** Null while the server was off. */
@Serializable
data class Load(val time: Long = 0, val cpuPercent: Double? = null, val memoryBytes: Long? = null)

/** The [entries] from the newest to the oldest. With [more], there are older ones. */
@Serializable
data class LogPage(val entries: List<LogEntry> = emptyList(), val more: Boolean = false)

/** [n] counts up in each log. */
@Serializable
data class LogEntry(
    val n: Long = 0,
    val time: Long = 0,
    val text: String = "",
    val error: Boolean = false,
    val request: LoggedRequest? = null,
)

@Serializable
data class LoggedRequest(
    val method: String = "",
    val path: String = "",
    /** 0 if the visitor left before there was an answer. */
    val status: Int = 0,
    val bytes: Long = 0,
    val ms: Double? = null,
    val country: String? = null,
    val bot: Boolean = false,
)

@Serializable
internal data class Refusal(val error: String = "")
