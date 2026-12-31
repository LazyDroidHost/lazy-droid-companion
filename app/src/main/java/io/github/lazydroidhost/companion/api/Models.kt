package io.github.lazydroidhost.companion.api

import kotlinx.serialization.Serializable

// The answers of the API, as far as they are used here. docs/API.md in LazyDroidHost/lazy-droid-host has all of it.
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
    /** Those on the phone, for HTTPS. They are only added there. */
    val certificates: List<Certificate> = emptyList(),
    /** Where websites can come from, next to GitHub's releases. They are only added there. Null if the phone doesn't know them yet. */
    val gitServers: List<GitServer>? = null,
    /** The small apps in which web apps run. They are only installed on the phone. */
    val runners: List<Runner> = emptyList(),
    /** Null if the phone doesn't say. Such a phone doesn't know [Site.displayName] and the question about the data of web apps either. */
    val runnerUpdates: RunnerUpdates? = null,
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
data class Domain(val state: String = "", val problem: String? = null, val routes: List<Route> = emptyList())

/** An address of the own domain. [site] is the ID of the website it leads to, or null if it leads elsewhere, for example to the admin page. */
@Serializable
data class Route(val address: String = "", val service: String = "", val site: String? = null)

/** [sites] are the IDs of the web apps in it. */
@Serializable
data class Runner(val number: Int = 0, val version: Long = 0, val sites: List<String> = emptyList())

/** Whether the Runners are as new as those that LazyDroidHost has with it. */
@Serializable
data class RunnerUpdates(
    val newest: Long = 0,
    /** The numbers of those that are older. */
    val outdated: List<Int> = emptyList(),
    /** Whether they can be updated without anybody at the phone. */
    val alone: Boolean = false,
    /** The one that is being updated right now. */
    val updating: Int? = null,
    val problem: String? = null,
)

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

/** For HTTPS on the local network. Several websites can share one. What the phone can't read is null. */
@Serializable
data class Certificate(
    val id: String = "",
    val name: String = "",
    /** self-signed, pem or pkcs12 */
    val kind: String = "",
    /** The names and addresses it is for. */
    val names: List<String> = emptyList(),
    val expiresAt: Long? = null,
    /** SHA-256, as AB:CD:... */
    val fingerprint: String? = null,
    /** The IDs of the websites that use it. */
    val sites: List<String> = emptyList(),
    /** Whether the admin page uses it. */
    val admin: Boolean = false,
)

/** A git server, without its password or private key. */
@Serializable
data class GitServer(
    val id: String = "",
    val name: String = "",
    /** Such as "ssh://git@git.example.com:2222". */
    val address: String = "",
    val host: String = "",
    /** ssh-key, password or none */
    val login: String = "",
    val publicKey: String? = null,
    /** Whether the password or key is on the phone. */
    val ready: Boolean = true,
    /** The IDs of the websites that come from there. */
    val sites: List<String> = emptyList(),
)

@Serializable
data class Site(
    val id: String = "",
    val name: String = "",
    /** What the user calls it. Null if it only has the name of its repository. */
    val displayName: String? = null,
    /** "owner/repo" on GitHub, or with the name of its git server in front. */
    val repo: String? = null,
    /** The ID of one of the [Status.gitServers]. Null if it comes from GitHub's releases. */
    val gitServer: String? = null,
    val branch: String? = null,
    /** The new name of the repository, if somebody has renamed it on GitHub. */
    val movedTo: String? = null,
    /** Those that were here before, in small letters, and still have data of their own. */
    val earlierRepos: List<String> = emptyList(),
    val port: Int = 0,
    /** automatic, ask or off */
    val updates: String = "",
    val singlePageApp: Boolean = false,
    val localNetwork: Boolean = false,
    val temporaryAddress: Boolean = false,
    /** Only for the local network. Null if the phone doesn't know HTTPS yet. */
    val https: Boolean? = null,
    /** Null until HTTPS was on for the first time. */
    val httpsPort: Int? = null,
    /** The ID of one of the [Status.certificates]. */
    val certificate: String? = null,
    /** Whether a web app may come without a signature. Null if the phone doesn't know this yet. */
    val allowUnsigned: Boolean? = null,
    /** The release that wasn't installed because it has no signature. */
    val unsigned: String? = null,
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
    /** Null if it's no web app, or if it doesn't want to know anything. */
    val appSettings: AppSettings? = null,
) {
    /** What in the live version can't be used, although it works. */
    val warning: String? get() = versions.firstOrNull { it.live }?.warning
}

/** What a web app wants to know from the user. [version] is the one that asks. With [waiting], it only goes live once it knows enough. */
@Serializable
data class AppSettings(val version: String = "", val waiting: Boolean = false, val settings: List<AppSetting> = emptyList())

@Serializable
data class AppSetting(
    val name: String = "",
    val label: String = "",
    val help: String? = null,
    /** text, number, switch or choice */
    val type: String = "text",
    val choices: List<String> = emptyList(),
    val required: Boolean = false,
    val secret: Boolean = false,
    /** The phone makes it up, unless somebody fills it in. */
    val generated: Boolean = false,
    /** Whether there is a value that isn't the default. */
    val filled: Boolean = false,
    /** What the web app gets now. Always null if it's [secret]. */
    val value: String? = null,
)

@Serializable
data class Version(
    val id: String = "", val tag: String = "", val repo: String = "", val installedAt: Long = 0, val live: Boolean = false, val bytes: Long? = null,
    /** What in it can't be used, although it works. Null if there is nothing, or if the phone doesn't know this yet. */
    val warning: String? = null,
)

/** [kind] is domain, temporary or local. */
@Serializable
data class SiteAddress(val kind: String = "", val url: String = "")

@Serializable
data class Recent(val requests: Long = 0, val visitors: Long = 0, val bytes: Long = 0)

/** [state] is off, needs-runner, needs-settings, starting, running or resting. */
@Serializable
data class Program(
    val state: String = "",
    /** The one it runs in, or the one it needs. Null if all are taken. */
    val runner: Int? = null,
    val runnerVersion: Long? = null,
    /** Whether it can still share one that is there. After that, its data is in there. */
    val canChooseRunner: Boolean = false,
    val trial: Boolean = false,
    /** The key that signed it. Null if nobody did, or if the phone is too old to say: then [Site.allowUnsigned] is null too. */
    val signer: String? = null,
)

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
data class Load(val time: Long = 0, val cpuPercent: Double? = null, val memoryBytes: Long? = null, val diskBytes: Long? = null)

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
