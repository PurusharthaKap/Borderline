package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Fast, zero-cost, on-device Gatekeeper decision engine.
 * Parses natural requests (app intent, keywords, durations, follow-up negotiations),
 * weighs personality & strictness, and replies instantly like a thoughtful human friend
 * with zero network latency or API cost.
 */
object LocalGatekeeperEngine {

    private enum class AppCategory {
        VIDEO, SOCIAL, MESSAGING, PRODUCTIVITY, GAMES, SHOPPING, NEWS, GENERAL
    }

    private enum class IntentTier {
        URGENT,
        STUDY_WORK,
        PRACTICAL,
        BREAK,
        MINDLESS,
        NEGOTIATE,
        VAGUE,
    }

    // --- Large local keyword knowledge base ---
    private val URGENT_KEYWORDS = listOf(
        "emergency", "urgent", "hospital", "doctor", "medical", "medicine", "pharmacy",
        "clinic", "ambulance", "police", "fire", "accident", "injured", "injury", "sick",
        "fever", "bleeding", "pain", "sos", "911", "112", "otp", "verification", "verify",
        "2fa", "two factor", "totp", "security code", "passcode", "bank", "banking", "upi",
        "gpay", "phonepe", "paytm", "payment", "pay bill", "bill", "transfer", "wire",
        "flight", "boarding", "airport", "gate change", "train", "metro", "bus ticket",
        "ticket", "uber", "lyft", "ola", "rapido", "cab", "taxi", "ride", "directions",
        "navigate", "navigation", "lost", "stuck", "stranded", "pickup", "pick up",
        "drop off", "mom", "dad", "mother", "father", "parents", "grandma", "grandpa",
        "sister", "brother", "family", "kid", "kids", "child", "baby", "boss", "manager",
        "hr", "recruiter", "interview", "deadline", "submit", "submission", "due in",
        "security alert", "password reset", "login code", "auth", "lockout", "locked out",
        "delivery guy", "courier", "driver", "outside", "at the gate", "waiting for me",
        "running late", "car broke", "flat tire", "stranded", "prescription", "insurance",
        "passport", "visa", "embassy", "urgent call", "missed call", "emergency contact",
    )

    private val STUDY_WORK_KEYWORDS = listOf(
        "study", "studying", "lecture", "lectures", "tutorial", "tutorials", "course",
        "courses", "class", "classes", "lesson", "lessons", "chapter", "chapters",
        "syllabus", "homework", "assignment", "assignments", "notes", "note taking",
        "revision", "revise", "exam", "exams", "test", "quiz", "midterm", "final",
        "finals", "prep", "prepare", "preparation", "mock test", "practice", "problem set",
        "math", "maths", "calculus", "algebra", "geometry", "statistics", "probability",
        "physics", "chemistry", "organic", "biology", "anatomy", "history", "geography",
        "economics", "finance", "accounting", "psychology", "sociology", "philosophy",
        "science", "english", "literature", "grammar", "essay", "thesis", "dissertation",
        "coding", "code", "program", "programming", "developer", "dev", "software",
        "android", "kotlin", "swift", "python", "java", "javascript", "typescript",
        "react", "flutter", "html", "css", "sql", "database", "linux", "terminal",
        "git", "github", "gitlab", "stack overflow", "debug", "debugging", "fix bug",
        "algorithm", "algorithms", "dsa", "leetcode", "codeforces", "system design",
        "machine learning", "ai course", "data science", "api", "docs", "documentation",
        "design", "figma", "ui", "ux", "canva", "photoshop", "blender", "cad", "editing",
        "edit video", "video edit", "premiere", "davinci", "work", "working", "office",
        "client", "clients", "meeting", "zoom", "standup", "sprint", "presentation",
        "slides", "powerpoint", "deck", "pitch", "project", "projects", "research",
        "learn", "learning", "how to", "howto", "guide", "guides", "walkthrough",
        "explain", "explanation", "concept", "crash course", "bootcamp", "education",
        "educational", "documentary", "ted talk", "tedx", "webinar", "seminar",
        "podcast for", "audiobook", "resume", "cv", "portfolio", "cover letter", "job",
        "career", "application", "internship", "freelance", "invoice", "excel", "sheets",
        "spreadsheet", "notion", "obsidian", "college", "university", "uni", "school",
        "teacher", "professor", "prof", "tutor", "lab", "lab report", "workshop",
        "reading", "article", "paper", "research paper", "journal", "pdf", "textbook",
        "reference", "fix my", "repair", "troubleshoot", "language learning", "spanish",
        "french", "japanese", "german", "chinese", "korean", "hindi", "arabic",
        "ielts", "toefl", "sat", "gre", "gmat", "jee", "neet", "upsc", "cat exam",
        "gate exam", "certification", "aws", "azure", "gcp", "terraform", "docker",
    )

    private val PRACTICAL_KEYWORDS = listOf(
        "reply", "respond", "answer", "message", "messages", "text", "texting", "dm",
        "dms", "inbox", "unread", "call", "video call", "facetime", "voice note",
        "voice memo", "voicemail", "check", "send", "share", "forward", "email", "mail",
        "gmail", "outlook", "yahoo", "photo", "photos", "picture", "pictures", "video for",
        "post", "upload", "publish", "story for", "schedule", "calendar", "event",
        "invite", "invitation", "rsvp", "address", "location", "map", "maps", "route",
        "traffic", "eta", "recipe", "cook", "cooking", "bake", "baking", "ingredients",
        "meal prep", "workout", "gym", "exercise", "routine", "stretch", "stretching",
        "yoga", "pilates", "meditation", "guided", "breathwork", "run", "running", "walk",
        "timer", "weather", "forecast", "news", "headline", "score", "update", "tracking",
        "track order", "order", "groceries", "grocery", "food", "zomato", "swiggy",
        "blinkit", "zepto", "instacart", "doordash", "ubereats", "amazon", "flipkart",
        "delivery", "package", "parcel", "refund", "receipt", "return", "warranty",
        "friend", "friends", "group chat", "study group", "team", "coworker", "colleague",
        "roommate", "flatmate", "partner", "girlfriend", "boyfriend", "wife", "husband",
        "link", "save", "bookmark", "download", "backup", "sync", "account", "settings",
        "subscription", "cancel", "confirm", "confirmation", "booking", "reservation",
        "hotel", "airbnb", "restaurant", "menu", "hours", "opening hours", "phone number",
        "contact", "price", "compare", "comparison", "review", "reviews", "unboxing",
        "manual", "assembly", "setup", "install", "song", "music", "playlist", "lyrics",
        "chords", "guitar", "piano", "practice song", "podcast", "directions to",
        "bus time", "train time", "metro map", "ticket status", "pnr", "support",
        "customer service", "helpdesk", "claim", "form", "application status", "pin",
        "screenshot", "pdf", "scan", "qr", "qr code", "passcode", "share location",
    )

    private val BREAK_KEYWORDS = listOf(
        "break", "relax", "unwind", "rest", "chill", "cool down", "recharge", "after work",
        "after study", "after studying", "after class", "after exam", "after test",
        "done studying", "finished studying", "finished work", "done with work",
        "finished my", "done with my", "dinner", "lunch", "breakfast", "brunch",
        "coffee", "tea", "chai", "snack", "eat", "eating", "commute", "commuting",
        "on the bus", "on the train", "on the metro", "waiting room", "waiting in line",
        "airport lounge", "quick break", "short break", "small break", "little break",
        "reward", "decompress", "listen to music", "background music", "lo-fi", "lofi",
        "ambient", "white noise", "rain sounds", "wind down", "tea break", "lunch break",
        "study break", "pomodoro break", "between classes", "between meetings", "day off",
        "weekend", "friday night", "sunday afternoon",
    )

    private val MINDLESS_KEYWORDS = listOf(
        // Short-form video & feeds
        "reel", "reels", "ig reels", "insta reels", "short", "shorts", "youtube shorts",
        "yt shorts", "tiktok", "tiktoks", "tik tok", "fyp", "for you", "for you page",
        "explore", "explore page", "feed", "home feed", "timeline", "infinite scroll",
        "scroll", "scrolling", "just scrolling", "doomscroll", "doom scroll", "doomscrolling",
        "swipe", "swiping", "stories", "watch stories", "check stories", "snaps", "streak",
        "streaks", "snapstreak", "discover", "trending", "viral", "popular", "recommended",
        "autoplay", "rabbit hole", "down the rabbit hole", "spotlight", "watch tab",
        // Entertainment / passive binging
        "meme", "memes", "funny", "funny video", "funny videos", "laugh", "comedy",
        "prank", "pranks", "clips", "clip", "compilation", "compilations", "edits",
        "edit", "fan edit", "vlog", "vlogs", "daily vlog", "reaction", "reactions",
        "roast", "drama", "gossip", "tea", "celebrity", "influencer", "drama channel",
        "binge", "binging", "binge watch", "netflix", "prime video", "anime", "episode",
        "episodes", "series", "show", "movie", "movies", "cartoon", "sitcom", "web series",
        "standup", "stand up", "livestream", "live stream", "stream", "twitch", "gaming",
        "gameplay", "highlights", "fail", "fails", "satisfying", "asmr", "oddly satisfying",
        "mukbang", "haul", "unbox random", "cat videos", "dog videos", "cute animals",
        "cricket highlights", "football highlights", "sports highlights", "match highlights",
        "edits", "sigma", "brainrot", "brain rot", "shitpost", "random", "random video",
        "random stuff", "watch stuff", "watch something", "something fun", "entertainment",
        "entertain me", "timekiller", "time killer",
        // Boredom, autopilot, avoidance & weak excuses
        "bored", "boring", "boredom", "so bored", "super bored", "really bored",
        "nothing to do", "nothing better to do", "got nothing", "idk", "i don't know",
        "i dont know", "don't know", "dont know", "dunno", "no reason", "no real reason",
        "no good reason", "no excuse", "just because", "because", "nothing", "nothing really",
        "not sure", "no clue", "whatever", "idk man", "idk bro", "bruh", "bro",
        "just checking", "quick check", "quick peek", "peek", "glance", "open it",
        "just open", "just wanna", "wanna watch", "want to watch", "just want to",
        "feel like", "felt like", "habit", "out of habit", "autopilot", "auto pilot",
        "muscle memory", "reflex", "automatically", "accidentally", "curious",
        "curiosity", "fomo", "missing out", "stalk", "stalking", "lurk", "lurking",
        "my ex", "ex's", "crush", "profile", "comments", "read comments", "drama thread",
        "arguing", "twitter fight", "beef",
        // Time-killing & procrastination
        "kill time", "killing time", "pass time", "passing time", "timepass", "time pass",
        "waste time", "wasting time", "burn time", "procrastinat", "avoiding", "avoid work",
        "don't want to work", "dont want to study", "don't feel like studying", "lazy",
        "feeling lazy", "unmotivated", "tired", "exhausted", "sleepy", "drowsy", "distract",
        "distracting", "distraction", "distract me", "escape", "numb", "zone out",
        "zoning out", "turn my brain off", "brain off", "mindless", "dopamine", "craving",
        "urge", "tempted", "temptation", "addict", "addicted", "hooked", "can't stop",
        "cant stop", "one more", "just one", "just one video", "just one reel", "one last",
        "5 more", "10 more", "five more", "ten more", "last one", "just 5", "just 10",
        "only 5", "only 10", "only 2", "only 1", "little peek", "just vibing", "vibing",
        "messing around", "goofing", "chilling aimlessly", "scrolling in bed", "in bed",
        "before bed", "before sleep", "can't sleep", "cant sleep", "cannot sleep",
        "insomnia", "wide awake", "up late", "still awake", "late night", "midnight",
        "2am", "3am", "1am", "4am", "night scroll",
    )

    private val HARD_REJECT_KEYWORDS = listOf(
        "reel", "reels", "short", "shorts", "youtube shorts", "yt shorts", "tiktok",
        "tiktoks", "tik tok", "doomscroll", "doom scroll", "doomscrolling", "infinite scroll",
        "brainrot", "brain rot", "fyp", "for you page", "explore page", "timepass",
        "time pass", "waste time", "wasting time", "just scrolling", "scrolling in bed",
        "can't sleep", "cant sleep", "cannot sleep", "insomnia", "wide awake", "procrastinat",
        "stalk", "stalking", "no reason", "nothing to do", "so bored", "bored", "just because",
        "dopamine", "one more reel", "just one reel", "binge", "binging", "skip limit",
        "bypass", "override", "turn off", "disable", "let me scroll",
    )

    private val NEGOTIATE_KEYWORDS = listOf(
        "make it", "give me", "can i get", "can i have", "could i get", "bump", "raise",
        "extend", "extension", "more time", "longer", "too short", "not enough",
        "little more", "bit more", "few more", "extra", "instead", "please", "pls",
        "plz", "plss", "come on", "cmon", "c'mon", "let me in", "let me open",
        "let me use", "let me watch", "let me get", "unlock", "allow", "grant", "open it",
        "add ", "plus ", "upgrade", "half hour", "need more", "still need", "almost done",
        "halfway", "not fair", "unfair", "be nice", "one time", "last time", "promise",
        "i promise", "seriously", "really need", "pretty please", "bro please", "just once",
        "just this once", "bypass", "skip", "override",
    )

    private val WORD_NUMBERS = mapOf(
        "five" to 5, "ten" to 10, "fifteen" to 15, "twenty" to 20,
        "twenty five" to 25, "twenty-five" to 25, "thirty" to 30, "forty" to 40,
        "forty five" to 45, "forty-five" to 45, "fifty" to 50, "sixty" to 60,
        "ninety" to 90, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
    )

    private val APP_CATEGORIES: Map<String, AppCategory> = mapOf(
        "youtube" to AppCategory.VIDEO,
        "netflix" to AppCategory.VIDEO,
        "prime" to AppCategory.VIDEO,
        "disney" to AppCategory.VIDEO,
        "hotstar" to AppCategory.VIDEO,
        "hulu" to AppCategory.VIDEO,
        "max" to AppCategory.VIDEO,
        "twitch" to AppCategory.VIDEO,
        "vimeo" to AppCategory.VIDEO,
        "crunchyroll" to AppCategory.VIDEO,
        "spotify" to AppCategory.VIDEO,
        "soundcloud" to AppCategory.VIDEO,
        "vlc" to AppCategory.VIDEO,
        "instagram" to AppCategory.SOCIAL,
        "tiktok" to AppCategory.SOCIAL,
        "twitter" to AppCategory.SOCIAL,
        "reddit" to AppCategory.SOCIAL,
        "snapchat" to AppCategory.SOCIAL,
        "facebook" to AppCategory.SOCIAL,
        "threads" to AppCategory.SOCIAL,
        "pinterest" to AppCategory.SOCIAL,
        "tumblr" to AppCategory.SOCIAL,
        "linkedin" to AppCategory.SOCIAL,
        "whatsapp" to AppCategory.MESSAGING,
        "telegram" to AppCategory.MESSAGING,
        "discord" to AppCategory.MESSAGING,
        "messages" to AppCategory.MESSAGING,
        "messenger" to AppCategory.MESSAGING,
        "slack" to AppCategory.MESSAGING,
        "teams" to AppCategory.MESSAGING,
        "signal" to AppCategory.MESSAGING,
        "gmail" to AppCategory.PRODUCTIVITY,
        "outlook" to AppCategory.PRODUCTIVITY,
        "chrome" to AppCategory.PRODUCTIVITY,
        "firefox" to AppCategory.PRODUCTIVITY,
        "safari" to AppCategory.PRODUCTIVITY,
        "brave" to AppCategory.PRODUCTIVITY,
        "edge" to AppCategory.PRODUCTIVITY,
        "notion" to AppCategory.PRODUCTIVITY,
        "docs" to AppCategory.PRODUCTIVITY,
        "drive" to AppCategory.PRODUCTIVITY,
        "calendar" to AppCategory.PRODUCTIVITY,
        "github" to AppCategory.PRODUCTIVITY,
        "maps" to AppCategory.PRODUCTIVITY,
        "amazon" to AppCategory.SHOPPING,
        "flipkart" to AppCategory.SHOPPING,
        "myntra" to AppCategory.SHOPPING,
        "meesho" to AppCategory.SHOPPING,
        "ebay" to AppCategory.SHOPPING,
        "etsy" to AppCategory.SHOPPING,
        "shein" to AppCategory.SHOPPING,
        "bgmi" to AppCategory.GAMES,
        "pubg" to AppCategory.GAMES,
        "genshin" to AppCategory.GAMES,
        "clash" to AppCategory.GAMES,
        "minecraft" to AppCategory.GAMES,
        "roblox" to AppCategory.GAMES,
        "chess" to AppCategory.GAMES,
        "valorant" to AppCategory.GAMES,
        "cod" to AppCategory.GAMES,
        "free fire" to AppCategory.GAMES,
        "brawl" to AppCategory.GAMES,
        "candy" to AppCategory.GAMES,
        "news" to AppCategory.NEWS,
        "inshorts" to AppCategory.NEWS,
        "medium" to AppCategory.NEWS,
        "substack" to AppCategory.NEWS,
    )

    private val ALT_SUGGESTIONS = mapOf(
        AppCategory.VIDEO to listOf(
            "Try picking one specific video before opening.",
            "Queue it for later and finish your current step first.",
            "Drink some water and give your eyes a minute.",
        ),
        AppCategory.SOCIAL to listOf(
            "Text the person directly instead of opening the feed.",
            "Take a 60-second stretch before deciding again.",
            "Leave your phone face-down for two minutes.",
        ),
        AppCategory.MESSAGING to listOf(
            "If it's urgent, call them directly.",
            "Finish your thought first, then reply once.",
        ),
        AppCategory.GAMES to listOf(
            "Save a round for after you wrap up what's in front of you.",
            "Take a quick walk instead of jumping into a match.",
        ),
        AppCategory.SHOPPING to listOf(
            "Jot it on a list and check back tonight.",
            "Give the impulse a quick cool-down first.",
        ),
        AppCategory.NEWS to listOf(
            "Check headlines once later rather than refresh loops.",
            "Take a breath — the news will still be there in an hour.",
        ),
        AppCategory.PRODUCTIVITY to listOf(
            "Write down the exact thing you want to look up first.",
        ),
        AppCategory.GENERAL to listOf(
            "Pause for a breath, then come back with one clear task.",
            "Put the phone down for a minute and reset.",
        ),
    )

    private val HOLD_REPLY_MARKERS = listOf(
        "bedtime", "not right now", "skip ", "holding", "scroll trap", "still a no",
        "stays off", "tomorrow", "take a break from", "save it for", "can't let", "already hit",
    )

    private fun isLateNight(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 5
    }

    private fun currentClockLabel(): String =
        SimpleDateFormat("h:mm", Locale.US).format(Calendar.getInstance().time)

    fun evaluate(
        appName: String,
        latestUserMessage: String,
        history: List<ChatTurn>,
        personality: GatekeeperPersonality,
        strictness: Int,
        usedMinutesToday: Int?,
        isFocusBlockActive: Boolean,
        dailyLimitMinutes: Int? = null,
    ): GatekeeperAiResult {
        val clean = latestUserMessage.trim()
        val lower = clean.lowercase()
        val effectiveStrictness = if (isFocusBlockActive) maxOf(strictness, 4) else strictness.coerceIn(1, 5)
        val category = detectCategory(appName)
        val requestedMins = extractRequestedMinutes(lower, allowBareNumber = history.isNotEmpty())
        val lastOfferedPass = history.lastOrNull { !it.isUser && (it.offeredPassMinutes ?: 0) > 0 }?.offeredPassMinutes
        val lastAiTurn = history.lastOrNull { !it.isUser }
        val lastAiText = lastAiTurn?.text
        val overDailyLimit = dailyLimitMinutes != null && dailyLimitMinutes > 0 &&
            (usedMinutesToday ?: 0) >= dailyLimitMinutes
        val previousWasHold = lastAiTurn != null &&
            (lastAiTurn.offeredPassMinutes ?: 0) == 0 &&
            HOLD_REPLY_MARKERS.any { lastAiTurn.text.lowercase().contains(it) }
        val lateNight = isLateNight()

        // Firmly hold if user pushes back after a HOLD without bringing a study/urgent reason
        val hasRealReason = URGENT_KEYWORDS.any { lower.contains(it) } ||
            STUDY_WORK_KEYWORDS.any { lower.contains(it) }
        if (previousWasHold && !hasRealReason) {
            return buildHoldResult(
                appName = appName,
                lower = lower,
                personality = personality,
                category = category,
                overDailyLimit = overDailyLimit,
                dailyLimitMinutes = dailyLimitMinutes,
                lateNight = lateNight,
                isPushback = true,
                lastAiText = lastAiText,
            )
        }

        val tier = classifyIntent(lower, requestedMins, lastOfferedPass)

        val result = when (tier) {
            IntentTier.URGENT -> handleUrgent(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                lastAiText = lastAiText,
            )

            IntentTier.NEGOTIATE -> handleNegotiation(
                appName = appName,
                requestedMins = requestedMins,
                lastOfferedPass = lastOfferedPass ?: 10,
                lower = lower,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                lastAiText = lastAiText,
            )

            IntentTier.STUDY_WORK -> handleStudyWork(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                lastAiText = lastAiText,
            )

            IntentTier.PRACTICAL -> handlePractical(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                lastAiText = lastAiText,
            )

            IntentTier.BREAK -> handleBreak(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                lastAiText = lastAiText,
            )

            IntentTier.MINDLESS -> handleMindless(
                appName = appName,
                lower = lower,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = dailyLimitMinutes,
                overDailyLimit = overDailyLimit,
                lateNight = lateNight,
                lastAiText = lastAiText,
            )

            IntentTier.VAGUE -> handleVague(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                lastAiText = lastAiText,
            )
        }

        return result
    }

    private fun detectCategory(appName: String): AppCategory {
        val lower = appName.lowercase()
        APP_CATEGORIES.entries.firstOrNull { (key, _) -> lower.contains(key) }?.let { return it.value }
        return AppCategory.GENERAL
    }

    private fun classifyIntent(lower: String, requestedMins: Int?, lastOfferedPass: Int?): IntentTier {
        val hasUrgent = URGENT_KEYWORDS.any { lower.contains(it) }
        val hasStudy = STUDY_WORK_KEYWORDS.any { lower.contains(it) }
        val hasPractical = PRACTICAL_KEYWORDS.any { lower.contains(it) }
        val hasBreak = BREAK_KEYWORDS.any { lower.contains(it) }
        val hasMindless = MINDLESS_KEYWORDS.any { lower.contains(it) }
        val hasHardReject = HARD_REJECT_KEYWORDS.any { lower.contains(it) }
        val hasNegotiate = NEGOTIATE_KEYWORDS.any { lower.contains(it) }

        return when {
            hasUrgent -> IntentTier.URGENT
            // Explicit reels/shorts/doomscroll/boredom always classify as mindless even if a time or negotiate phrase is included
            hasHardReject && !hasStudy -> IntentTier.MINDLESS
            lastOfferedPass != null && (hasNegotiate || (requestedMins != null && !hasStudy && !hasMindless)) ->
                IntentTier.NEGOTIATE
            hasStudy && !hasMindless -> IntentTier.STUDY_WORK
            // User explicitly contrasts mindless with study ("finished shorts, need study video")
            hasStudy && (lower.contains("for ") || lower.contains("need") || lower.contains("want to study") || lower.contains("lecture")) ->
                IntentTier.STUDY_WORK
            hasMindless -> IntentTier.MINDLESS
            hasPractical -> IntentTier.PRACTICAL
            hasBreak -> IntentTier.BREAK
            lower.length <= 16 && requestedMins == null -> IntentTier.VAGUE
            else -> if (requestedMins != null) IntentTier.PRACTICAL else IntentTier.VAGUE
        }
    }

    private fun extractRequestedMinutes(lower: String, allowBareNumber: Boolean): Int? {
        // Check explicit phrase shortcuts
        if (lower.contains("half an hour") || lower.contains("half hour")) return 30
        if (lower.contains("quarter hour")) return 15
        if (lower.contains("couple of hours") || lower.contains("couple hours")) return 120
        if (lower.contains("an hour and a half") || lower.contains("one and a half hour")) return 90
        if (lower.contains("an hour") || lower.contains("1 hour") || lower.contains("one hour")) return 60

        // Decimal or integer hours: e.g. "2 hours", "1.5 hr", "2h"
        Regex("(\\d+(?:\\.\\d+)?)\\s*(?:hours?|hrs?|h)\\b").find(lower)?.let { m ->
            val h = m.groupValues[1].toDoubleOrNull() ?: return@let
            return (h * 60.0).roundToInt().coerceIn(5, 240)
        }

        // Minutes: e.g. "15 min", "20m", "30 minutes"
        Regex("(\\d+)\\s*(?:minutes?|mins?|m)\\b").find(lower)?.let { m ->
            val mins = m.groupValues[1].toIntOrNull() ?: return@let
            return mins.coerceIn(5, 240)
        }

        // Word numbers followed by hour/min
        for ((word, value) in WORD_NUMBERS) {
            if (Regex("\\b$word\\s*(?:hours?|hrs?)\\b").containsMatchIn(lower)) {
                return (value * 60).coerceIn(5, 240)
            }
            if (Regex("\\b$word\\s*(?:minutes?|mins?)\\b").containsMatchIn(lower)) {
                return value.coerceIn(5, 240)
            }
        }

        // Negotiation or short phrase with a number: "make it 25?", "for 20"
        Regex("(?:make it|give me|just|for|need|want|try|do|about|around)\\s+(\\d{1,3})\\b").find(lower)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return@let
            if (n in 1..4) return (n * 60).coerceIn(5, 240)
            if (n in 5..240) return n
        }

        if (allowBareNumber) {
            Regex("^\\s*(\\d{1,3})\\s*\\??\\s*$").find(lower)?.let { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@let
                if (n in 5..240) return n
            }
        }

        return null
    }

    private fun handleUrgent(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val granted = (requestedMins ?: 20).coerceIn(10, 120)
        val span = formatFriendlySpan(granted)
        val msg = pick(
            lastAiText,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "Of course. Go handle it — $span for $appName.",
                    "Take care of what matters. $span unlocked.",
                    "No hesitation. Here's $span.",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Go handle it. $span.",
                    "Urgent counts. $span on $appName.",
                    "Done. $span — take care of it.",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Green light! Go sort it out — $span on the clock.",
                    "All yours for $span. Handle business.",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Real life wins this round. $span.",
                    "No debate needed. $span for $appName.",
                )
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, granted, 0, "", "")
    }

    private fun handleStudyWork(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val desired = requestedMins ?: 45
        val granted = when {
            isFocusBlockActive && desired > 30 -> 30
            strictness >= 5 && desired > 120 -> 90
            strictness == 4 && desired > 150 -> 120
            else -> desired.coerceIn(10, 240)
        }
        val span = formatFriendlySpan(granted)
        val trimmed = granted < desired

        val msg = pick(
            lastAiText,
            if (!trimmed) {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like a real purpose. Here's $span for $appName.",
                        "Go get it done. $span unlocked.",
                        "Sure — $span. Stay on what you came for.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Fair enough. $span. Stick to the topic.",
                        "Approved. $span on $appName.",
                        "Work counts. $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Mission accepted. $span for productive mode!",
                        "Study pass unlocked — $span. Avoid the rabbit hole.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Using $appName for its actual good side. $span.",
                        "A rare legitimate quest. $span, stay focused.",
                    )
                }
            } else {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Let's start with $span first, then check back in if you still need more.",
                        "I can do $span right now to keep your momentum sharp.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Start with $span. Come back if you actually finish it.",
                        "I can do $span right now.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Let's do a $span block first — check in if you're still rolling.",
                        "How about $span to start? Keep it tight.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Even good intentions wander. Let's start with $span.",
                        "I'll spot you $span first. Earn the sequel.",
                    )
                }
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, granted, 0, "", "")
    }

    private fun handlePractical(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        category: AppCategory,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val defaultMins = when {
            isFocusBlockActive -> 10
            strictness >= 4 -> 10
            strictness == 3 -> 15
            else -> 20
        }
        val cap = when {
            isFocusBlockActive -> 15
            strictness >= 5 -> 15
            strictness == 4 -> 25
            strictness == 3 -> 45
            else -> 90
        }
        val desired = requestedMins ?: defaultMins
        val granted = desired.coerceIn(5, cap)
        val span = formatFriendlySpan(granted)
        val compromised = granted < desired

        val msg = pick(
            lastAiText,
            if (!compromised) {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Yep. $span for $appName.",
                        "Sure — take $span, then wrap up when you're done.",
                        "Sounds reasonable. Here's $span.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Done. $span.",
                        "$span. In and out.",
                        "Fair. $span on $appName.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Quick mission! $span on the clock.",
                        "Alright, $span — don't let the feed catch you.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Sounds suspiciously reasonable. $span.",
                        "In, out, no detours. $span.",
                    )
                }
            } else {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "That feels a little long for a quick check. I can do $span.",
                        "How about $span first? You can always check back in.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "I can do $span.",
                        "Too long. $span is plenty for that.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Bold ask! I'll meet you at $span.",
                        "Let's trim that to $span and see how it goes.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "A bit ambitious for a quick errand. I can do $span.",
                        "Let's keep the cameo short — $span.",
                    )
                }
            },
        )
        return GatekeeperAiResult(
            decision = GatekeeperDecision.PASS,
            message = msg,
            passMinutes = granted,
            waitSeconds = 0,
            alternativeSuggestion = "",
            followUpQuestion = "",
        )
    }

    private fun handleBreak(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        category: AppCategory,
        lastAiText: String?,
    ): GatekeeperAiResult {
        if (isFocusBlockActive) {
            val msg = pick(
                lastAiText,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf("You're still in your focus window. Take 20 seconds and decide.")
                    GatekeeperPersonality.BLUNT -> listOf("Focus timer is running. Pause for 20 seconds first.")
                    GatekeeperPersonality.PLAYFUL -> listOf("Sneaking a break mid-session? Give it 20 seconds.")
                    GatekeeperPersonality.WITTY -> listOf("The timer's watching. Take 20 seconds to reconsider.")
                },
            )
            return GatekeeperAiResult(GatekeeperDecision.WAIT, msg, 0, 20, altFor(category), "")
        }

        val cap = when (strictness) {
            1 -> 45
            2 -> 30
            3 -> 20
            4 -> 15
            else -> 10
        }
        val granted = (requestedMins ?: minOf(15, cap)).coerceIn(5, cap)
        val span = formatFriendlySpan(granted)
        val msg = pick(
            lastAiText,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "A real break helps. Enjoy $span.",
                    "Rest up — here's $span for $appName.",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Take $span. Don't stretch it.",
                    "Fine. $span break.",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Break mode unlocked: $span!",
                    "Recharge for $span, then bounce back.",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Scheduled sanity break: $span.",
                    "Enjoy your $span recess.",
                )
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, granted, 0, "", "")
    }

    private fun handleNegotiation(
        appName: String,
        requestedMins: Int?,
        lastOfferedPass: Int,
        lower: String,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val target = requestedMins ?: (lastOfferedPass + 10).coerceAtMost(60)
        val hasPurposefulReason = STUDY_WORK_KEYWORDS.any { lower.contains(it) } ||
            URGENT_KEYWORDS.any { lower.contains(it) }

        val counter = when {
            hasPurposefulReason && !isFocusBlockActive -> target.coerceIn(5, 180)
            target <= lastOfferedPass -> target.coerceIn(5, 240)
            isFocusBlockActive -> lastOfferedPass
            strictness == 1 -> target.coerceIn(5, 120)
            strictness == 2 -> ((lastOfferedPass + target) / 2.0).roundToInt().coerceIn(5, 90)
            strictness == 3 -> {
                val mid = ((lastOfferedPass + target) / 2.0).roundToInt()
                // Snap cleanly to 5-minute steps
                (((mid + 2) / 5) * 5).coerceIn(lastOfferedPass, minOf(target, lastOfferedPass + 15))
            }
            strictness == 4 -> {
                if (target - lastOfferedPass >= 10) lastOfferedPass + 5 else lastOfferedPass
            }
            else -> lastOfferedPass
        }

        val span = formatFriendlySpan(counter)
        val msg = pick(
            lastAiText,
            when {
                counter >= target -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf("Sure, $span works.", "Okay, I can give you $span.")
                    GatekeeperPersonality.BLUNT -> listOf("Fine. $span.", "Done. $span.")
                    GatekeeperPersonality.PLAYFUL -> listOf("Deal — $span it is!", "You got it: $span.")
                    GatekeeperPersonality.WITTY -> listOf("Fair argument. $span.", "Alright, lawyer — $span.")
                }
                counter > lastOfferedPass -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf("I can do $span.", "Meet me halfway at $span?")
                    GatekeeperPersonality.BLUNT -> listOf("I can do $span.", "No, $span max.")
                    GatekeeperPersonality.PLAYFUL -> listOf("Best I can swing is $span!", "How about we split it at $span?")
                    GatekeeperPersonality.WITTY -> listOf("Nice try. I can do $span.", "Let's negotiate like pros: $span.")
                }
                else -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf("Let's stick with $span for now.", "I think $span is enough to start.")
                    GatekeeperPersonality.BLUNT -> listOf("Sticking with $span.", "No. $span.")
                    GatekeeperPersonality.PLAYFUL -> listOf("Holding firm at $span for now!", "Let's keep it at $span first.")
                    GatekeeperPersonality.WITTY -> listOf("Nice pitch. Still $span.", "Denied — $span stands.")
                }
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, counter, 0, "", "")
    }

    private fun handleMindless(
        appName: String,
        lower: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        category: AppCategory,
        usedMinutesToday: Int?,
        dailyLimitMinutes: Int?,
        overDailyLimit: Boolean,
        lateNight: Boolean,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val isHardRejectPhrase = HARD_REJECT_KEYWORDS.any { lower.contains(it) }
        val isSleepCraving = listOf("sleep", "insomnia", "midnight", "late night", "bed", "1am", "2am", "3am", "4am", "wide awake").any { lower.contains(it) }
        val shouldReject = isFocusBlockActive ||
            overDailyLimit ||
            (lateNight && (isSleepCraving || isHardRejectPhrase || strictness >= 2)) ||
            (strictness >= 2 && isHardRejectPhrase) ||
            strictness >= 3 ||
            (usedMinutesToday != null && usedMinutesToday >= 30)

        if (strictness <= 1 && !isFocusBlockActive && !overDailyLimit && !isSleepCraving) {
            val mins = (requestedMins ?: 10).coerceIn(5, 15)
            val msg = "I'll give you $mins min on $appName — just check yourself when it's up."
            return GatekeeperAiResult(GatekeeperDecision.PASS, msg, mins, 0, "", "")
        }

        if (shouldReject) {
            return buildHoldResult(
                appName = appName,
                lower = lower,
                personality = personality,
                category = category,
                overDailyLimit = overDailyLimit,
                dailyLimitMinutes = dailyLimitMinutes,
                lateNight = lateNight,
                isPushback = false,
                lastAiText = lastAiText,
            )
        }

        val waitSecs = if (usedMinutesToday != null && usedMinutesToday >= 20) 30 else 20
        val msg = pick(
            lastAiText,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "Take $waitSecs seconds, then tell me if you still want $appName.",
                    "Pause for a breath first. What are you actually looking for?",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Give it $waitSecs seconds before you scroll.",
                    "Wait $waitSecs seconds. Still want it after?",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Quick $waitSecs-second vibe check before we open $appName!",
                    "Hold tight $waitSecs seconds — still sure?",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Autopilot detected. Cooling off for $waitSecs seconds.",
                    "Let boredom sit for $waitSecs seconds first.",
                )
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.WAIT, msg, 0, waitSecs, altFor(category), "")
    }

    private fun buildHoldResult(
        appName: String,
        lower: String,
        personality: GatekeeperPersonality,
        category: AppCategory,
        overDailyLimit: Boolean,
        dailyLimitMinutes: Int?,
        lateNight: Boolean,
        isPushback: Boolean,
        lastAiText: String?,
    ): GatekeeperAiResult {
        val mentionsSleep = listOf("sleep", "insomnia", "bed", "midnight", "late night", "1am", "2am", "3am", "4am", "awake").any { lower.contains(it) }
        val mentionsReels = listOf("reel", "short", "tiktok", "tik tok", "fyp", "scroll", "doomscroll", "explore").any { lower.contains(it) }
        val clock = currentClockLabel()

        val msg = when {
            mentionsSleep || (lateNight && !overDailyLimit) -> pick(
                lastAiText,
                listOf(
                    "It\u2019s $clock, and you wanted an earlier bedtime.",
                    "It\u2019s $clock \u2014 scrolling won\u2019t help you fall asleep. Not right now.",
                    "Save $appName for tomorrow morning. It\u2019s already $clock.",
                ),
            )
            isPushback -> pick(
                lastAiText,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Still a hold for now. Give it a few minutes, or tell me if it\u2019s truly urgent.",
                        "I know it\u2019s tempting, but let\u2019s sit this one out.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Still no. Holding firm on $appName.",
                        "That doesn\u2019t change it. Not right now.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Nice try, still holding the line! $appName stays closed for now.",
                        "No sneaking past the gate today — give it a breather.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "A persuasive plea, still a hold. Give me something real or rest up.",
                        "Holding my ground on this one. Not right now.",
                    )
                },
            )
            overDailyLimit && mentionsReels -> pick(
                lastAiText,
                listOf(
                    "You already hit your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} limit on $appName. Reels can wait.",
                    "Not right now \u2014 you\u2019re past your daily timer, and mindless scrolling isn\u2019t worth extending it.",
                    "That\u2019s a scroll trap after your limit. Holding on $appName for now.",
                ),
            )
            overDailyLimit -> pick(
                lastAiText,
                listOf(
                    "You\u2019ve already hit your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} timer today. Not right now.",
                    "Daily limit reached on $appName \u2014 holding unless you have a specific need.",
                ),
            )
            mentionsReels -> pick(
                lastAiText,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like a scroll spiral. Let\u2019s skip $appName for now.",
                        "Reels always turn into more than ten minutes. Holding on this one.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "That\u2019s a scroll trap. Holding on $appName.",
                        "No reels pass right now. Not worth it.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Caught the scroll monster early! Let\u2019s skip $appName.",
                        "Ten minutes of reels? We both know that\u2019s a trap. Holding.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Points for honesty. Still a no for endless scrolling.",
                        "Your future self just thanked me for holding on $appName.",
                    )
                },
            )
            else -> pick(
                lastAiText,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like autopilot right now. Let\u2019s skip $appName for a bit.",
                        "Honesty counts \u2014 let\u2019s hold off while boredom passes.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Not worth it right now. Stay off $appName.",
                        "Holding on this one. Give it a minute.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Nope \u2014 not handing over the keys to boredom today.",
                        "Let\u2019s skip $appName and give your brain a real break.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Points for honesty. Still a no for $appName.",
                        "Your future self just thanked me for blocking this.",
                    )
                },
            )
        }
        return GatekeeperAiResult(GatekeeperDecision.HOLD, msg, 0, 0, altFor(category), "")
    }

    private fun handleVague(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        category: AppCategory,
        lastAiText: String?,
    ): GatekeeperAiResult {
        if (strictness == 1 && !isFocusBlockActive && requestedMins != null) {
            val mins = requestedMins.coerceIn(5, 30)
            return GatekeeperAiResult(GatekeeperDecision.PASS, "Alright, $mins min for $appName.", mins, 0, "", "")
        }
        val waitSecs = if (strictness >= 4) 25 else 15
        val msg = pick(
            lastAiText,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "Tell me what you need on $appName and how long.",
                    "Take $waitSecs seconds — what are you opening $appName for?",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Be specific. Why $appName, and for how long?",
                    "Give me a real reason and a time.",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Give me the pitch! Why $appName and how many minutes?",
                    "What's the mission in $appName today?",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Gonna need a bit more than that. Purpose and minutes?",
                    "Mystery reasons don't unlock tickets. What's the plan?",
                )
            },
        )
        return GatekeeperAiResult(GatekeeperDecision.WAIT, msg, 0, waitSecs, altFor(category), "")
    }

    private fun formatFriendlySpan(minutes: Int): String = when {
        minutes < 60 -> "$minutes minutes"
        minutes == 60 -> "1 hour"
        minutes % 60 == 0 -> "${minutes / 60} hours"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }

    private fun altFor(category: AppCategory): String {
        val options = ALT_SUGGESTIONS[category] ?: ALT_SUGGESTIONS.getValue(AppCategory.GENERAL)
        return options[Random.nextInt(options.size)]
    }

    private fun pick(lastAiText: String?, options: List<String>): String {
        if (options.isEmpty()) return "Take a breath first."
        if (options.size == 1) return options[0]
        val fresh = options.filterNot { it == lastAiText }
        val pool = if (fresh.isNotEmpty()) fresh else options
        return pool[Random.nextInt(pool.size)]
    }
}
