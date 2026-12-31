package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

import com.example.data.GatekeeperKnowledgeBase.AppCategory
import com.example.data.GatekeeperKnowledgeBase.SituationTag

/**
 * Fast, zero-cost, on-device Gatekeeper decision engine.
 * Parses natural requests (app intent, keywords, durations, follow-up negotiations),
 * weighs personality & strictness, and replies instantly like a thoughtful human friend
 * with zero network latency or API cost.
 */
object LocalGatekeeperEngine {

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
        // Medical & safety emergencies
        "emergency", "urgent", "hospital", "er", "doctor", "dr", "medical", "medicine",
        "medication", "pharmacy", "chemist", "clinic", "ambulance", "police", "fire",
        "firefighters", "accident", "crash", "injured", "injury", "hurt", "sick", "ill",
        "fever", "bleeding", "pain", "chest pain", "allergy", "allergic", "asthma", "inhaler",
        "epipen", "fainted", "dizzy", "migraine", "panic attack", "mental health", "crisis",
        "helpline", "sos", "911", "112", "100", "102", "108", "999", "first aid", "cpr",
        "prescription", "dosage", "poison", "burn", "fracture", "blood test", "lab result",
        "scan report", "covid", "infection", "dentist emergency", "vet", "vet clinic",
        // Security, auth & banking
        "otp", "verification", "verify", "2fa", "two factor", "totp", "security code",
        "passcode", "bank", "banking", "upi", "gpay", "phonepe", "paytm", "bhim", "payment",
        "pay bill", "bill", "transfer", "wire", "neft", "rtgs", "imps", "ach", "swift",
        "fraud", "scam", "unauthorized", "stolen card", "block card", "freeze card",
        "chargeback", "security alert", "password reset", "login code", "auth", "authenticator",
        "lockout", "locked out", "kyc", "account locked", "compromised", "breach", "payroll",
        "salary issue", "overdue", "late fee", "rent due", "tax deadline", "insurance",
        // Travel, transit & roadside
        "flight", "boarding", "boarding pass", "airport", "gate change", "flight delay",
        "cancelled flight", "train", "metro", "bus ticket", "ticket", "uber", "lyft", "ola",
        "rapido", "namma yatri", "cab", "taxi", "ride", "directions", "navigate", "navigation",
        "lost", "stuck", "stranded", "pickup", "pick up", "drop off", "car broke", "breakdown",
        "flat tire", "tow truck", "roadside", "out of gas", "out of fuel", "locked keys",
        "running late", "missed train", "missed bus", "missed flight", "terminal", "customs",
        "passport", "visa", "embassy", "consulate", "immigration", "missing luggage",
        // Family, caregiving & dependents
        "mom", "dad", "mother", "father", "parents", "grandma", "grandpa", "grandparent",
        "sister", "brother", "sibling", "family", "kid", "kids", "child", "children", "baby",
        "toddler", "daycare", "school nurse", "school call", "spouse", "caregiver", "elderly",
        "relative", "funeral", "bereavement", "missing", "urgent call", "missed call",
        "emergency contact", "call back asap", "needs help",
        // Critical work, academic & home issues
        "boss", "manager", "director", "ceo", "hr", "recruiter", "interview", "offer letter",
        "deadline", "submit", "submission", "due in", "due tonight", "due now", "final warning",
        "production down", "prod down", "outage", "incident", "sev1", "sev0", "pagerduty",
        "on call", "oncall", "server down", "bug in prod", "hotfix", "rollback", "client emergency",
        "delivery guy", "courier", "driver", "outside", "at the gate", "waiting for me",
        "doorbell", "intercom", "power outage", "blackout", "water leak", "gas leak",
        "burst pipe", "flooding", "locksmith", "plumber", "electrician", "evacuation",
        "earthquake", "storm warning", "cyclone", "flood warning", "amber alert", "legal notice",
        "court date", "bail", "lawyer", "attorney", "exam portal", "admit card", "hall ticket",
    ).plus(GatekeeperKnowledgeBase.EXTRA_URGENT_KEYWORDS).distinct()

    private val STUDY_WORK_KEYWORDS = listOf(
        // Core academics & coursework
        "study", "studying", "lecture", "lectures", "tutorial", "tutorials", "course",
        "courses", "class", "classes", "lesson", "lessons", "chapter", "chapters",
        "syllabus", "homework", "assignment", "assignments", "notes", "note taking",
        "revision", "revise", "exam", "exams", "test", "quiz", "quizzes", "midterm", "final",
        "finals", "prep", "prepare", "preparation", "mock test", "practice", "problem set",
        "worksheet", "flashcards", "anki", "past paper", "marking scheme", "rubric",
        "project report", "case study", "term paper", "bibliography", "citations", "abstract",
        // Subjects & disciplines
        "math", "maths", "calculus", "algebra", "linear algebra", "geometry", "trigonometry",
        "statistics", "probability", "discrete math", "differential", "physics", "mechanics",
        "thermodynamics", "electromagnetism", "quantum", "chemistry", "organic", "inorganic",
        "biochemistry", "biology", "genetics", "microbiology", "anatomy", "physiology",
        "history", "geography", "civics", "political science", "economics", "microeconomics",
        "macroeconomics", "finance", "accounting", "taxation", "auditing", "psychology",
        "sociology", "philosophy", "ethics", "law", "constitutional", "medicine", "nursing",
        "pharmacology", "architecture", "engineering", "civil", "mechanical", "electrical",
        "electronics", "science", "english", "literature", "grammar", "writing", "essay",
        "thesis", "dissertation", "research",
        // Programming, CS & IT
        "coding", "code", "program", "programming", "developer", "dev", "software",
        "android", "ios", "kotlin", "swift", "python", "java", "javascript", "typescript",
        "rust", "golang", "cpp", "c++", "csharp", "ruby", "php", "react", "nextjs", "vue",
        "angular", "flutter", "compose", "jetpack", "html", "css", "tailwind", "nodejs",
        "django", "flask", "spring boot", "sql", "postgres", "mysql", "mongodb", "redis",
        "database", "graphql", "rest api", "linux", "bash", "shell", "terminal", "vim",
        "git", "github", "gitlab", "bitbucket", "pull request", "code review", "stack overflow",
        "debug", "debugging", "fix bug", "bugfix", "refactor", "unit test", "testing",
        "algorithm", "algorithms", "dsa", "leetcode", "codeforces", "hackerrank", "system design",
        "machine learning", "deep learning", "nlp", "llm", "ai course", "data science",
        "data analysis", "pandas", "numpy", "pytorch", "tensorflow", "api", "docs",
        "documentation", "sdk", "cybersecurity", "networking", "tcp", "cloud", "kubernetes",
        "k8s", "ci/cd", "devops", "aws", "azure", "gcp", "terraform", "docker", "ansible",
        // Design, media & creative work
        "design", "figma", "sketch", "ui", "ux", "wireframe", "prototype", "canva",
        "photoshop", "illustrator", "indesign", "lightroom", "after effects", "blender",
        "cad", "autocad", "solidworks", "3d model", "editing", "edit video", "video edit",
        "color grading", "premiere", "davinci", "capcut desktop", "audacity", "music production",
        "ableton", "fl studio", "logic pro", "typography", "branding", "copywriting",
        // Professional, business & career
        "work", "working", "office", "client", "clients", "meeting", "zoom", "google meet",
        "standup", "sprint", "retro", "scrum", "kanban", "jira", "linear", "confluence",
        "presentation", "slides", "powerpoint", "keynote", "deck", "pitch", "proposal",
        "project", "projects", "roadmap", "spec", "prd", "rfc", "postmortem", "quarterly",
        "okr", "kpi", "analytics", "dashboard", "excel", "sheets", "spreadsheet", "pivot table",
        "vlookup", "power bi", "tableau", "notion", "obsidian", "roam", "crm", "salesforce",
        "hubspot", "marketing", "seo", "campaign", "sales", "outreach", "contract", "invoice",
        "bookkeeping", "freelance", "consulting", "resume", "cv", "portfolio", "cover letter",
        "job", "career", "application", "internship", "onboarding", "training", "compliance",
        // Learning formats & self-improvement
        "learn", "learning", "how to", "howto", "guide", "guides", "walkthrough", "explain",
        "explanation", "concept", "crash course", "bootcamp", "education", "educational",
        "documentary", "ted talk", "tedx", "webinar", "seminar", "workshop", "conference",
        "keynote talk", "podcast for", "audiobook", "college", "university", "uni", "school",
        "teacher", "professor", "prof", "tutor", "lab", "lab report", "reading book",
        "reading a book", "reading notes", "reading docs", "reading paper", "article",
        "paper", "research paper", "arxiv", "journal", "pdf", "textbook", "reference",
        "fix my", "repair", "troubleshoot", "diy", "manual guide",
        // Languages & competitive exams
        "language learning", "duolingo", "spanish", "french", "japanese", "german", "chinese",
        "mandarin", "korean", "hindi", "arabic", "italian", "portuguese", "ielts", "toefl",
        "sat", "act", "gre", "gmat", "lsat", "mcat", "jee", "neet", "upsc", "cat exam",
        "gate exam", "ssc", "nda", "bar exam", "cfa", "cpa", "pmp", "certification", "coursera",
        "udemy", "edx", "khan academy", "brilliant", "mit ocw",
    ).plus(GatekeeperKnowledgeBase.EXTRA_STUDY_WORK_KEYWORDS).distinct()

    private val PRACTICAL_KEYWORDS = listOf(
        // Communication & coordination
        "reply", "respond", "answer", "message", "messages", "text", "texting", "dm",
        "dms", "inbox", "unread", "call", "video call", "facetime", "voice note",
        "voice memo", "voicemail", "check", "send", "share", "forward", "email", "mail",
        "gmail", "outlook", "yahoo", "proton", "reply to", "ping", "follow up", "confirm",
        "confirmation", "invite", "invitation", "rsvp", "group chat", "study group", "team",
        "coworker", "colleague", "roommate", "flatmate", "neighbor", "landlord", "partner",
        "girlfriend", "boyfriend", "wife", "husband", "friend", "friends", "birthday wish",
        "congratulate", "thank you", "apologize", "coordinate", "plan with", "meet up",
        // Uploads, media sharing & admin
        "photo", "photos", "picture", "pictures", "video for", "post", "upload", "publish",
        "story for", "schedule", "calendar", "event", "reminder", "alarm", "timer", "todo",
        "to-do", "checklist", "link", "save", "bookmark", "download", "backup", "sync",
        "account", "settings", "subscription", "cancel", "unsubscribe", "update app",
        "form", "application status", "register", "registration", "renew", "renewal", "id",
        "screenshot", "scan", "qr", "qr code", "sign document", "e-sign", "notarize",
        "print", "printing", "file", "upload document", "cloud storage",
        // Maps, travel & local info
        "address", "location", "map", "maps", "route", "traffic", "eta", "directions to",
        "share location", "pin", "bus time", "train time", "metro map", "ticket status",
        "pnr", "flight status", "parking", "gas station", "charging station", "atm",
        "booking", "reservation", "hotel", "airbnb", "restaurant", "table booking", "menu",
        "hours", "opening hours", "phone number", "contact", "weather", "forecast", "aqi",
        // Food, cooking & errands
        "recipe", "cook", "cooking", "bake", "baking", "ingredients", "meal prep",
        "grocery", "groceries", "shopping list", "food", "order food", "zomato", "swiggy",
        "blinkit", "zepto", "instacart", "doordash", "ubereats", "bigbasket", "amazon",
        "flipkart", "delivery", "package", "parcel", "tracking", "track order", "order",
        "refund", "receipt", "return", "exchange", "warranty", "replacement", "claim",
        "complaint", "support", "customer service", "helpdesk", "live chat", "price",
        "compare", "comparison", "review", "reviews", "size chart", "manual", "assembly",
        "setup", "install", "unboxing", "restock", "refill", "laundry", "dry clean",
        // Health, fitness & mindfulness
        "workout", "gym", "exercise", "routine", "stretch", "stretching", "yoga", "pilates",
        "meditation", "guided", "breathwork", "breathing", "run", "running", "walk", "walking",
        "steps", "cycling", "swim", "swimming", "warmup", "warm up", "cooldown", "calories",
        "macros", "protein", "water intake", "appointment", "reschedule", "therapy",
        "checkup", "vaccination", "lab", "dentist", "optometrist", "physio",
        // Utility, news, finance checks & hobbies
        "news", "headline", "score", "match score", "update", "budget", "expense", "split bill",
        "splitwise", "emi", "statement", "balance", "song", "music", "playlist", "lyrics",
        "chords", "tabs", "guitar", "piano", "violin", "drums", "practice song", "metronome",
        "tuner", "podcast", "audiobook", "translator", "translate", "currency", "exchange rate",
        "dictionary", "unit conversion", "pet care", "dog walker", "plant care", "watering",
        "wifi", "router", "electricity", "gas bill", "water bill", "internet bill",
    ).plus(GatekeeperKnowledgeBase.EXTRA_PRACTICAL_KEYWORDS).distinct()

    private val BREAK_KEYWORDS = listOf(
        // Earned post-task transitions
        "break", "relax", "unwind", "rest", "chill", "cool down", "recharge", "after work",
        "after study", "after studying", "after class", "after exam", "after test",
        "after meeting", "after shift", "after workout", "after gym", "after chores",
        "done studying", "finished studying", "finished work", "done with work",
        "finished my", "done with my", "wrapped up", "all done", "clocked out", "off the clock",
        "completed my", "hit my goal", "earned it", "earned a break",
        // Meals, drinks & snacks
        "dinner", "lunch", "breakfast", "brunch", "supper", "coffee", "coffee break",
        "chai", "tea break", "lunch break", "dinner break", "snack", "eat", "eating",
        "hydrate", "water break", "milk tea", "matcha", "espresso", "juice",
        // Commute & waiting moments
        "commute", "commuting", "on the bus", "on the train", "on the metro", "on the subway",
        "in the cab", "waiting room", "waiting in line", "in a queue", "airport lounge",
        "layover", "on break", "halftime", "intermission", "between classes", "between meetings",
        "between sets", "between chapters", "between tasks",
        // Short intentional recovery
        "quick break", "short break", "small break", "little break", "5 min break",
        "10 min break", "15 min break", "study break", "pomodoro break", "work break",
        "mental break", "eye break", "screen break", "reward", "treat myself", "decompress",
        "wind down", "breather", "catch my breath", "power down", "reset", "pause",
        // Background audio & ambient
        "listen to music", "background music", "study music", "lo-fi", "lofi", "ambient",
        "white noise", "brown noise", "rain sounds", "nature sounds", "fireplace",
        "instrumental", "jazz", "chillhop", "binaural",
        // Off-duty time
        "day off", "weekend", "saturday", "sunday", "friday night", "friday evening",
        "sunday afternoon", "sunday morning", "holiday", "vacation", "pto", "leave",
    ).plus(GatekeeperKnowledgeBase.EXTRA_BREAK_KEYWORDS).distinct()

    private val MINDLESS_KEYWORDS = listOf(
        // Short-form video & algorithmic feeds
        "reel", "reels", "ig reels", "insta reels", "short", "shorts", "youtube shorts",
        "yt shorts", "tiktok", "tiktoks", "tik tok", "fyp", "for you", "for you page",
        "explore", "explore page", "feed", "home feed", "timeline", "infinite scroll",
        "scroll", "scrolling", "just scrolling", "doomscroll", "doom scroll", "doomscrolling",
        "swipe", "swiping", "stories", "watch stories", "check stories", "snaps", "streak",
        "streaks", "snapstreak", "discover", "trending", "viral", "popular", "recommended",
        "autoplay", "rabbit hole", "down the rabbit hole", "spotlight", "watch tab",
        "refresh feed", "pull to refresh", "refreshing", "new posts", "algorithm",
        "mindless scroll", "endless scroll", "keep scrolling", "bedtime scroll",
        // Passive entertainment, gossip & binging
        "meme", "memes", "funny", "funny video", "funny videos", "laugh", "comedy",
        "prank", "pranks", "clips", "clip", "compilation", "compilations", "edits",
        "edit", "fan edit", "vlog", "vlogs", "daily vlog", "reaction", "reactions",
        "roast", "drama", "gossip", "celebrity", "influencer", "drama channel", "tea spill",
        "spilling tea", "binge", "binging", "binge watch", "netflix", "prime video", "anime",
        "episode", "episodes", "series", "show", "movie", "movies", "cartoon", "sitcom",
        "web series", "kdrama", "reality tv", "standup", "stand up", "livestream", "live stream",
        "stream", "twitch", "gaming", "gameplay", "let's play", "walkthrough stream",
        "highlights", "fail", "fails", "fail compilation", "satisfying", "asmr",
        "oddly satisfying", "mukbang", "haul", "unbox random", "cat videos", "dog videos",
        "cute animals", "pet videos", "cricket highlights", "football highlights",
        "sports highlights", "match highlights", "nba highlights", "sigma", "brainrot",
        "brain rot", "shitpost", "random", "random video", "random stuff", "watch stuff",
        "watch something", "something fun", "entertainment", "entertain me", "timekiller",
        "time killer", "conspiracy", "tier list", "top 10", "watch later", "deep dive random",
        "window shopping", "browse clothes", "browse deals", "impulse buy", "doom shopping",
        // Boredom, autopilot, curiosity & weak excuses
        "bored", "boring", "boredom", "so bored", "super bored", "really bored", "dead bored",
        "nothing to do", "nothing better to do", "got nothing", "idk", "i don't know",
        "i dont know", "don't know", "dont know", "dunno", "no reason", "no real reason",
        "no good reason", "no excuse", "just because", "because", "nothing", "nothing really",
        "not sure", "no clue", "whatever", "idk man", "idk bro", "bruh", "bro", "meh",
        "just checking", "quick check", "quick peek", "peek", "glance", "open it",
        "just open", "just wanna", "wanna watch", "want to watch", "just want to",
        "feel like", "felt like", "habit", "out of habit", "autopilot", "auto pilot",
        "muscle memory", "reflex", "automatically", "accidentally", "curious", "curiosity",
        "fomo", "missing out", "stalk", "stalking", "lurk", "lurking", "my ex", "ex's",
        "crush", "profile", "check profile", "comments", "read comments", "comment section",
        "drama thread", "arguing", "twitter fight", "beef", "ratio", "troll", "trolling",
        "cancel culture", "rage bait", "ragebait", "clickbait", "likes", "followers",
        "views", "notifications", "check notifs", "who viewed", "see who liked",
        // Procrastination, avoidance, cravings & late-night traps
        "kill time", "killing time", "pass time", "passing time", "timepass", "time pass",
        "waste time", "wasting time", "burn time", "procrastinat", "avoiding", "avoid work",
        "avoid studying", "don't want to work", "dont want to study", "don't feel like studying",
        "dont feel like working", "lazy", "feeling lazy", "unmotivated", "zero motivation",
        "tired", "exhausted", "sleepy", "drowsy", "distract", "distracting", "distraction",
        "distract me", "escape", "numb", "zone out", "zoning out", "turn my brain off",
        "brain off", "mindless", "dopamine", "dopamine hit", "craving", "urge", "tempted",
        "temptation", "addict", "addicted", "hooked", "can't stop", "cant stop", "one more",
        "just one", "just one video", "just one reel", "just one short", "one last",
        "5 more", "10 more", "five more", "ten more", "last one", "just 5", "just 10",
        "only 5", "only 10", "only 2", "only 1", "little peek", "just vibing", "vibing",
        "messing around", "goofing", "chilling aimlessly", "scrolling in bed", "in bed",
        "before bed", "before sleep", "can't sleep", "cant sleep", "cannot sleep",
        "insomnia", "wide awake", "up late", "still awake", "late night", "midnight",
        "1am", "2am", "3am", "4am", "night scroll", "3am scroll", "revenge bedtime",
    ).plus(GatekeeperKnowledgeBase.EXTRA_MINDLESS_KEYWORDS).distinct()

    private val HARD_REJECT_KEYWORDS = listOf(
        "reel", "reels", "ig reels", "insta reels", "short", "shorts", "youtube shorts",
        "yt shorts", "tiktok", "tiktoks", "tik tok", "doomscroll", "doom scroll",
        "doomscrolling", "infinite scroll", "endless scroll", "mindless scroll",
        "brainrot", "brain rot", "fyp", "for you page", "explore page", "timepass",
        "time pass", "waste time", "wasting time", "just scrolling", "scrolling in bed",
        "bedtime scroll", "night scroll", "3am scroll", "revenge bedtime", "can't sleep",
        "cant sleep", "cannot sleep", "insomnia", "wide awake", "procrastinat",
        "avoiding", "avoid work", "avoid studying", "stalk", "stalking", "my ex",
        "no reason", "no real reason", "nothing to do", "so bored", "super bored",
        "dead bored", "bored", "just because", "dopamine", "dopamine hit",
        "one more reel", "just one reel", "just one short", "binge", "binging",
        "binge watch", "rage bait", "ragebait", "twitter fight", "doom shopping",
        "skip limit", "bypass", "override", "turn off", "disable", "let me scroll",
    ).plus(GatekeeperKnowledgeBase.EXTRA_HARD_REJECT_KEYWORDS).distinct()

    private val NEGOTIATE_KEYWORDS = listOf(
        "make it", "give me", "can i get", "can i have", "could i get", "could i have",
        "bump", "raise", "extend", "extension", "more time", "longer", "too short",
        "not enough", "little more", "bit more", "few more", "extra", "instead",
        "please", "pls", "plz", "plss", "plsss", "come on", "cmon", "c'mon", "aw come on",
        "let me in", "let me open", "let me use", "let me watch", "let me get", "unlock",
        "allow", "grant", "open it", "add ", "plus ", "upgrade", "half hour", "need more",
        "still need", "almost done", "almost finished", "halfway", "nearly there",
        "not fair", "unfair", "be nice", "have a heart", "mercy", "one time", "last time",
        "promise", "i promise", "cross my heart", "swear", "seriously", "really need",
        "pretty please", "bro please", "just once", "just this once", "cut me some slack",
        "hook me up", "do me a solid", "just a sec", "just a minute", "compromise",
        "meet me halfway", "split the difference", "what about", "how about",
        "bypass", "skip", "override", "ignore the limit", "turn off limit",
    ).plus(GatekeeperKnowledgeBase.EXTRA_NEGOTIATE_KEYWORDS).distinct()

    private val WORD_NUMBERS = mapOf(
        "five" to 5, "ten" to 10, "fifteen" to 15, "twenty" to 20,
        "twenty five" to 25, "twenty-five" to 25, "thirty" to 30, "forty" to 40,
        "forty five" to 45, "forty-five" to 45, "fifty" to 50, "sixty" to 60,
        "ninety" to 90, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
    )

    private val APP_CATEGORIES: Map<String, AppCategory> = mapOf(
        // Video & Audio
        "youtube" to AppCategory.VIDEO,
        "netflix" to AppCategory.VIDEO,
        "prime" to AppCategory.VIDEO,
        "disney" to AppCategory.VIDEO,
        "hotstar" to AppCategory.VIDEO,
        "jiocinema" to AppCategory.VIDEO,
        "sonyliv" to AppCategory.VIDEO,
        "hulu" to AppCategory.VIDEO,
        "max" to AppCategory.VIDEO,
        "peacock" to AppCategory.VIDEO,
        "apple tv" to AppCategory.VIDEO,
        "twitch" to AppCategory.VIDEO,
        "kick" to AppCategory.VIDEO,
        "vimeo" to AppCategory.VIDEO,
        "crunchyroll" to AppCategory.VIDEO,
        "funimation" to AppCategory.VIDEO,
        "spotify" to AppCategory.VIDEO,
        "soundcloud" to AppCategory.VIDEO,
        "vlc" to AppCategory.VIDEO,
        "mx player" to AppCategory.VIDEO,
        // Social
        "instagram" to AppCategory.SOCIAL,
        "tiktok" to AppCategory.SOCIAL,
        "twitter" to AppCategory.SOCIAL,
        "x.com" to AppCategory.SOCIAL,
        "reddit" to AppCategory.SOCIAL,
        "snapchat" to AppCategory.SOCIAL,
        "facebook" to AppCategory.SOCIAL,
        "threads" to AppCategory.SOCIAL,
        "bluesky" to AppCategory.SOCIAL,
        "mastodon" to AppCategory.SOCIAL,
        "pinterest" to AppCategory.SOCIAL,
        "tumblr" to AppCategory.SOCIAL,
        "linkedin" to AppCategory.SOCIAL,
        "bereal" to AppCategory.SOCIAL,
        "quora" to AppCategory.SOCIAL,
        // Messaging
        "whatsapp" to AppCategory.MESSAGING,
        "telegram" to AppCategory.MESSAGING,
        "discord" to AppCategory.MESSAGING,
        "messages" to AppCategory.MESSAGING,
        "messenger" to AppCategory.MESSAGING,
        "slack" to AppCategory.MESSAGING,
        "teams" to AppCategory.MESSAGING,
        "signal" to AppCategory.MESSAGING,
        "wechat" to AppCategory.MESSAGING,
        "viber" to AppCategory.MESSAGING,
        "line" to AppCategory.MESSAGING,
        "imessage" to AppCategory.MESSAGING,
        // Productivity
        "gmail" to AppCategory.PRODUCTIVITY,
        "outlook" to AppCategory.PRODUCTIVITY,
        "chrome" to AppCategory.PRODUCTIVITY,
        "firefox" to AppCategory.PRODUCTIVITY,
        "safari" to AppCategory.PRODUCTIVITY,
        "brave" to AppCategory.PRODUCTIVITY,
        "edge" to AppCategory.PRODUCTIVITY,
        "opera" to AppCategory.PRODUCTIVITY,
        "arc" to AppCategory.PRODUCTIVITY,
        "notion" to AppCategory.PRODUCTIVITY,
        "obsidian" to AppCategory.PRODUCTIVITY,
        "docs" to AppCategory.PRODUCTIVITY,
        "sheets" to AppCategory.PRODUCTIVITY,
        "slides" to AppCategory.PRODUCTIVITY,
        "drive" to AppCategory.PRODUCTIVITY,
        "calendar" to AppCategory.PRODUCTIVITY,
        "github" to AppCategory.PRODUCTIVITY,
        "maps" to AppCategory.PRODUCTIVITY,
        "chatgpt" to AppCategory.PRODUCTIVITY,
        "claude" to AppCategory.PRODUCTIVITY,
        "gemini" to AppCategory.PRODUCTIVITY,
        // Shopping
        "amazon" to AppCategory.SHOPPING,
        "flipkart" to AppCategory.SHOPPING,
        "myntra" to AppCategory.SHOPPING,
        "meesho" to AppCategory.SHOPPING,
        "ajio" to AppCategory.SHOPPING,
        "nykaa" to AppCategory.SHOPPING,
        "zomato" to AppCategory.SHOPPING,
        "swiggy" to AppCategory.SHOPPING,
        "blinkit" to AppCategory.SHOPPING,
        "zepto" to AppCategory.SHOPPING,
        "ebay" to AppCategory.SHOPPING,
        "etsy" to AppCategory.SHOPPING,
        "shein" to AppCategory.SHOPPING,
        "temu" to AppCategory.SHOPPING,
        "walmart" to AppCategory.SHOPPING,
        "target" to AppCategory.SHOPPING,
        "aliexpress" to AppCategory.SHOPPING,
        // Games
        "bgmi" to AppCategory.GAMES,
        "pubg" to AppCategory.GAMES,
        "genshin" to AppCategory.GAMES,
        "honkai" to AppCategory.GAMES,
        "clash" to AppCategory.GAMES,
        "minecraft" to AppCategory.GAMES,
        "roblox" to AppCategory.GAMES,
        "chess" to AppCategory.GAMES,
        "valorant" to AppCategory.GAMES,
        "cod" to AppCategory.GAMES,
        "free fire" to AppCategory.GAMES,
        "brawl" to AppCategory.GAMES,
        "candy" to AppCategory.GAMES,
        "subway" to AppCategory.GAMES,
        "among us" to AppCategory.GAMES,
        "fortnite" to AppCategory.GAMES,
        "fifa" to AppCategory.GAMES,
        "steam" to AppCategory.GAMES,
        "epic games" to AppCategory.GAMES,
        "lichess" to AppCategory.GAMES,
        // News & Reading
        "news" to AppCategory.NEWS,
        "inshorts" to AppCategory.NEWS,
        "dailyhunt" to AppCategory.NEWS,
        "medium" to AppCategory.NEWS,
        "substack" to AppCategory.NEWS,
        "bbc" to AppCategory.NEWS,
        "cnn" to AppCategory.NEWS,
        "reuters" to AppCategory.NEWS,
        "nyt" to AppCategory.NEWS,
        "guardian" to AppCategory.NEWS,
        "flipboard" to AppCategory.NEWS,
        "feedly" to AppCategory.NEWS,
        "pocket" to AppCategory.NEWS,
        "kindle" to AppCategory.NEWS,
    ) + GatekeeperKnowledgeBase.EXTRA_APP_CATEGORIES

    private val ALT_SUGGESTIONS = mapOf(
        AppCategory.VIDEO to listOf(
            "Try picking one specific video before opening.",
            "Queue it for later and finish your current step first.",
            "Drink some water and give your eyes a minute.",
            "Switch to audio or a playlist so your hands stay free.",
            "Decide your exact stopping point before pressing play.",
            "Save it to Watch Later — if you still care tonight, watch it then.",
        ),
        AppCategory.SOCIAL to listOf(
            "Text the person directly instead of opening the feed.",
            "Take a 60-second stretch before deciding again.",
            "Leave your phone face-down for two minutes.",
            "Step away from the screen and grab a glass of water.",
            "Write down what you were curious about — check it during your next break.",
            "Try three slow breaths; most scroll urges fade fast.",
        ),
        AppCategory.MESSAGING to listOf(
            "If it's urgent, call them directly.",
            "Finish your thought first, then reply once.",
            "Mute noisy group chats for an hour and check them together later.",
            "Jot down the reply you want to send so it doesn't slip your mind.",
            "Batch your messages at the end of this focus block.",
        ),
        AppCategory.GAMES to listOf(
            "Save a round for after you wrap up what's in front of you.",
            "Take a quick walk instead of jumping into a match.",
            "Do 10 quick stretches to burn off the restless energy.",
            "Set a checkpoint for your current task — reward yourself after.",
            "Grab a snack or water before deciding whether to queue up.",
        ),
        AppCategory.SHOPPING to listOf(
            "Jot it on a list and check back tonight.",
            "Give the impulse a quick cool-down first.",
            "Wait 24 hours — if you still need it tomorrow, buy it then.",
            "Close the cart and compare whether you already own something similar.",
            "Check your monthly budget before opening the storefront.",
        ),
        AppCategory.NEWS to listOf(
            "Check headlines once later rather than refresh loops.",
            "Take a breath — the news will still be there in an hour.",
            "Pick one calm summary later instead of live scrolling.",
            "Step outside for two minutes; real air beats breaking alerts.",
            "Write down your next task before falling into a headline rabbit hole.",
        ),
        AppCategory.PRODUCTIVITY to listOf(
            "Write down the exact thing you want to look up first.",
            "Open only the single tab you need, then close it when done.",
            "Keep a scratchpad handy so you don't drift into unrelated tabs.",
            "Decide what 'done' looks like before unlocking.",
        ),
        AppCategory.GENERAL to listOf(
            "Pause for a breath, then come back with one clear task.",
            "Put the phone down for a minute and reset.",
            "Stand up, roll your shoulders, and check what actually matters right now.",
            "Drink a glass of water and give the urge 60 seconds to pass.",
            "Write down the next tiny step on paper and do just that.",
        ),
    ).mapValues { (category, list) ->
        (list + GatekeeperKnowledgeBase.EXTRA_ALT_SUGGESTIONS[category].orEmpty()).distinct()
    }

    private val HOLD_REPLY_MARKERS = listOf(
        "bedtime", "not right now", "skip ", "holding", "scroll trap", "still a no",
        "stays off", "stays closed", "stays locked", "tomorrow", "take a break from",
        "save it for", "can't let", "already hit", "past your", "daily limit", "timer today",
        "scroll spiral", "scroll monster", "not worth it", "sit this one out", "hold off",
        "blocking this", "gate stays shut", "standing firm", "firm no", "hard pass",
        "no pass right now", "give your brain a real break", "no dice", "closed for now",
        "wait 24 hours", "your wallet", "no doom-shopping", "flash sales", "save the cart",
        "one more match", "queueing on tilt", "gacha pulls", "ending on your own terms",
        "match queue", "won\u2019t make the task smaller", "protecting future you",
        "avoidance feels sweet", "low motivation", "five minutes of the real task",
        "tough tasks feel lighter", "refreshing breaking headlines", "news loops",
        "nervous system", "world will still update", "drama feeds", "outrage bait",
        "gossip detour", "curiosity spiral", "curiosity about drama", "checking who viewed",
        "comment fights", "blue light", "sleep debt", "close your eyes",
        "recycle the same posts", "autopilot social", "no scroll pass", "aimless watching",
        "autoplay trap", "quick session", "skipping aimless", "protect your focus",
        "swipe denied", "nice try, algorithm", "saved you from", "algorithm loses",
        "dodged a", "30-second clip", "infinite swipe", "attention span",
        "zero nutritional value", "autoplay lever", "short clips feel tiny",
        "saving your afternoon", "saving your energy",
    )

    private val SHORT_KEYWORD_REGEXES: Map<String, Regex> by lazy {
        val allKeywords = URGENT_KEYWORDS + STUDY_WORK_KEYWORDS + PRACTICAL_KEYWORDS +
            BREAK_KEYWORDS + MINDLESS_KEYWORDS + HARD_REJECT_KEYWORDS + NEGOTIATE_KEYWORDS
        allKeywords
            .filter { it.length <= 4 && it.all { ch -> ch.isLetterOrDigit() } }
            .distinct()
            .associateWith { Regex("\\b${Regex.escape(it)}\\b") }
    }

    private fun containsAnyKeyword(lower: String, keywords: List<String>): Boolean =
        keywords.any { kw ->
            val shortRegex = SHORT_KEYWORD_REGEXES[kw]
            if (shortRegex != null) shortRegex.containsMatchIn(lower) else lower.contains(kw)
        }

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
        val situation = GatekeeperKnowledgeBase.detectSituation(lower)
        val requestedMins = extractRequestedMinutes(lower, allowBareNumber = history.isNotEmpty())
        val lastOfferedPass = history.lastOrNull { !it.isUser && (it.offeredPassMinutes ?: 0) > 0 }?.offeredPassMinutes
        val lastAiTurn = history.lastOrNull { !it.isUser }
        val lastAiText = lastAiTurn?.text
        val recentAiTexts = history.filter { !it.isUser }.takeLast(12).map { it.text }.toSet()
        val overDailyLimit = dailyLimitMinutes != null && dailyLimitMinutes > 0 &&
            (usedMinutesToday ?: 0) >= dailyLimitMinutes
        val previousWasHold = lastAiTurn != null &&
            (lastAiTurn.offeredPassMinutes ?: 0) == 0 &&
            HOLD_REPLY_MARKERS.any { lastAiTurn.text.lowercase().contains(it) }
        val lateNight = isLateNight()

        // Firmly hold if user pushes back after a HOLD without bringing a study/urgent reason
        val hasRealReason = containsAnyKeyword(lower, URGENT_KEYWORDS) ||
            containsAnyKeyword(lower, STUDY_WORK_KEYWORDS)
        if (previousWasHold && !hasRealReason) {
            return buildHoldResult(
                appName = appName,
                lower = lower,
                personality = personality,
                category = category,
                situation = situation,
                overDailyLimit = overDailyLimit,
                dailyLimitMinutes = dailyLimitMinutes,
                lateNight = lateNight,
                isPushback = true,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )
        }

        val tier = classifyIntent(lower, requestedMins, lastOfferedPass)

        val result = when (tier) {
            IntentTier.URGENT -> handleUrgent(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                situation = situation,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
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
                recentAiTexts = recentAiTexts,
            )

            IntentTier.STUDY_WORK -> handleStudyWork(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                situation = situation,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )

            IntentTier.PRACTICAL -> handlePractical(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                situation = situation,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )

            IntentTier.BREAK -> handleBreak(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                situation = situation,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )

            IntentTier.MINDLESS -> handleMindless(
                appName = appName,
                lower = lower,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                situation = situation,
                usedMinutesToday = usedMinutesToday,
                dailyLimitMinutes = dailyLimitMinutes,
                overDailyLimit = overDailyLimit,
                lateNight = lateNight,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )

            IntentTier.VAGUE -> handleVague(
                appName = appName,
                requestedMins = requestedMins,
                personality = personality,
                strictness = effectiveStrictness,
                isFocusBlockActive = isFocusBlockActive,
                category = category,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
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
        val hasUrgent = containsAnyKeyword(lower, URGENT_KEYWORDS)
        val hasStudy = containsAnyKeyword(lower, STUDY_WORK_KEYWORDS)
        val hasPractical = containsAnyKeyword(lower, PRACTICAL_KEYWORDS)
        val hasBreak = containsAnyKeyword(lower, BREAK_KEYWORDS)
        val hasMindless = containsAnyKeyword(lower, MINDLESS_KEYWORDS)
        val hasHardReject = containsAnyKeyword(lower, HARD_REJECT_KEYWORDS)
        val hasNegotiate = containsAnyKeyword(lower, NEGOTIATE_KEYWORDS)

        val isExplicitBreakAfterWork = hasBreak && listOf(
            "finished studying", "done studying", "after studying", "after study",
            "finished work", "done with work", "after work", "after class",
            "after exam", "after test", "study break", "pomodoro break",
            "taking a break", "taking a quick break", "taking a short break",
            "quick break", "short break",
        ).any { lower.contains(it) }

        return when {
            hasUrgent -> IntentTier.URGENT
            // Explicit reels/shorts/doomscroll/boredom always classify as mindless even if a time or negotiate phrase is included
            hasHardReject && !hasStudy -> IntentTier.MINDLESS
            lastOfferedPass != null && (hasNegotiate || (requestedMins != null && !hasStudy && !hasMindless)) ->
                IntentTier.NEGOTIATE
            isExplicitBreakAfterWork && !hasMindless -> IntentTier.BREAK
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
        situation: SituationTag,
        lastAiText: String?,
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        val granted = (requestedMins ?: 20).coerceIn(10, 120)
        val span = formatFriendlySpan(granted)
        val situationReplies = GatekeeperKnowledgeBase.situationUrgentReplies(situation, appName, span, personality)
        val baseReplies = when (personality) {
            GatekeeperPersonality.GENTLE -> listOf(
                "Of course. Go handle it — $span for $appName.",
                "Take care of what matters. $span unlocked.",
                "No hesitation. Here's $span.",
                "Real life comes first. Take $span on $appName.",
                "Got you covered — $span is open. Hope everything goes smoothly.",
                "Go ahead right away. $span unlocked for $appName.",
                "That sounds important. Here's $span, no questions asked.",
                "Take a breath and handle it. $span on the clock.",
            )
            GatekeeperPersonality.BLUNT -> listOf(
                "Go handle it. $span.",
                "Urgent counts. $span on $appName.",
                "Done. $span — take care of it.",
                "Approved immediately. $span.",
                "No delay. $span on $appName.",
                "Handle it first, worry about screen time later. $span.",
                "Open. $span. Go.",
                "Priority pass granted: $span.",
            )
            GatekeeperPersonality.PLAYFUL -> listOf(
                "Green light! Go sort it out — $span on the clock.",
                "All yours for $span. Handle business.",
                "Fast pass activated! $span for $appName.",
                "Gate's wide open — go crush it. $span unlocked.",
                "VIP emergency lane! Here's $span on $appName.",
                "Say less — $span granted. Go handle that!",
                "Zero friction today. $span is yours.",
                "Boom, unlocked for $span. Take care of it!",
            )
            GatekeeperPersonality.WITTY -> listOf(
                "Real life wins this round. $span.",
                "No debate needed. $span for $appName.",
                "Even a strict gatekeeper steps aside for that. $span.",
                "Priority override engaged. $span on $appName.",
                "That actually beats the algorithm. $span.",
                "Consider the drawbridge lowered. $span.",
                "Not a single eyebrow raised. $span unlocked.",
                "Actual urgency detected — a rare treat. $span.",
            )
        }
        val msg = pick(lastAiText, recentAiTexts, (situationReplies + baseReplies).distinct())
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, granted, 0, "", "")
    }

    private fun handleStudyWork(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        situation: SituationTag,
        lastAiText: String?,
        recentAiTexts: Set<String>,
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

        val situationReplies = GatekeeperKnowledgeBase.situationStudyReplies(situation, appName, span, trimmed, personality)
        val baseReplies = if (!trimmed) {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like a real purpose. Here's $span for $appName.",
                        "Go get it done. $span unlocked.",
                        "Sure — $span. Stay on what you came for.",
                        "Glad to help you focus. $span on $appName.",
                        "You've got this. Here's $span — stick close to your task.",
                        "Intentional time well spent. $span unlocked.",
                        "Go ahead and make some progress. $span for $appName.",
                        "Sounds solid. Take $span and keep the distractions muted.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Fair enough. $span. Stick to the topic.",
                        "Approved. $span on $appName.",
                        "Work counts. $span.",
                        "Use it for the task, nothing else. $span.",
                        "Clear goal. $span unlocked.",
                        "Go get it done. $span.",
                        "$span on $appName. Stay off the feed.",
                        "Productive pass. $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Mission accepted. $span for productive mode!",
                        "Study pass unlocked — $span. Avoid the rabbit hole.",
                        "Big-brain mode activated! $span on $appName.",
                        "Lock in and knock it out — $span on the clock!",
                        "Go level up! $span unlocked, side quests banned.",
                        "Respect the hustle. $span for $appName.",
                        "Productive pass cleared for takeoff — $span!",
                        "Go learn something cool. $span is yours.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Using $appName for its actual good side. $span.",
                        "A rare legitimate quest. $span, stay focused.",
                        "Look at you being intentional. $span.",
                        "Approved — try not to let autoplay hijack the syllabus. $span.",
                        "The algorithm is confused by your focus. $span on $appName.",
                        "Educational detour cleared. $span, eyes on the prize.",
                        "Scholarly credentials accepted. $span.",
                        "A noble mission on dangerous turf. $span.",
                    )
                }
            } else {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Let's start with $span first, then check back in if you still need more.",
                        "I can do $span right now to keep your momentum sharp.",
                        "Let's break this into a $span block — easier to stay focused.",
                        "How about $span to get rolling? You can always ask for more after.",
                        "Starting with $span keeps the session fresh. Go get it.",
                        "I'll open $appName for $span first so it stays intentional.",
                        "A focused $span sprint is a great start. Come back when it wraps.",
                        "Let's ease in with $span and check progress at the timer.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Start with $span. Come back if you actually finish it.",
                        "I can do $span right now.",
                        "$span first. Prove the focus, then ask again.",
                        "Too big a block in one go. Take $span.",
                        "Capped at $span for now. Use it well.",
                        "Short leash while we lock in: $span.",
                        "$span now, check back if you need round two.",
                        "Work in chunks. $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Let's do a $span block first — check in if you're still rolling.",
                        "How about $span to start? Keep it tight.",
                        "Round one: $span! Show me you beat the sidebar.",
                        "Let's pace it like a pro — $span on the clock first!",
                        "Opening with a $span power block. Come back for the encore!",
                        "Speedrun mindset: $span unlocked. Stay sharp!",
                        "I'll spot you $span first — bonus round available after.",
                        "Start crisp with $span, then re-up if you're flying.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Even good intentions wander. Let's start with $span.",
                        "I'll spot you $span first. Earn the sequel.",
                        "A marathon starts with $span — and zero tab drift.",
                        "Let's call it Act One: $span on $appName.",
                        "Confidence is great; checkpoints are better. $span.",
                        "I'm rationing the focus fuel to $span for now.",
                        "Start with $span — we'll negotiate the director's cut later.",
                        "Keeping the plot tight: $span first.",
                    )
                }
            }
        val msg = pick(lastAiText, recentAiTexts, (situationReplies + baseReplies).distinct())
        return GatekeeperAiResult(GatekeeperDecision.PASS, msg, granted, 0, "", "")
    }

    private fun handlePractical(
        appName: String,
        requestedMins: Int?,
        personality: GatekeeperPersonality,
        strictness: Int,
        isFocusBlockActive: Boolean,
        category: AppCategory,
        situation: SituationTag,
        lastAiText: String?,
        recentAiTexts: Set<String>,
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

        val situationReplies = if (!compromised) {
            GatekeeperKnowledgeBase.situationPracticalReplies(situation, category, appName, span)
        } else {
            emptyList()
        }
        val baseReplies = if (!compromised) {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Yep. $span for $appName.",
                        "Sure — take $span, then wrap up when you're done.",
                        "Sounds reasonable. Here's $span.",
                        "Go ahead and handle it. $span unlocked.",
                        "Easy yes — $span on $appName.",
                        "Take $span, do what you need, and hop back out.",
                        "Clear errand. Here's $span.",
                        "Of course — $span is plenty to get that sorted.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Done. $span.",
                        "$span. In and out.",
                        "Fair. $span on $appName.",
                        "Handle it. $span.",
                        "Approved. Don't linger — $span.",
                        "Quick pass: $span.",
                        "$span unlocked. Close it when you're done.",
                        "Reasonable. $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Quick mission! $span on the clock.",
                        "Alright, $span — don't let the feed catch you.",
                        "Errand pass issued: $span. Move fast!",
                        "Sneak in, do the thing, sneak out. $span!",
                        "Green light for $span — dodge the distractions!",
                        "All yours for $span. Eyes on the target!",
                        "Speedy pass unlocked — $span on $appName.",
                        "Handle your business and bounce! $span.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Sounds suspiciously reasonable. $span.",
                        "In, out, no detours. $span.",
                        "A practical errand — how refreshing. $span.",
                        "Pass granted: $span. Beware of 'just one more'.",
                        "Clearing the path for $span. Keep the cameo brief.",
                        "Your reason passes inspection. $span on $appName.",
                        "Brief business approved. $span.",
                        "Zero drama detected. Enjoy your $span.",
                    )
                }
            } else {
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "That feels a little long for a quick check. I can do $span.",
                        "How about $span first? You can always check back in.",
                        "Let's keep this one light at $span so it doesn't pull you in.",
                        "I'll unlock $span for now — should be plenty to wrap that up.",
                        "A shorter $span pass keeps things balanced. Ready?",
                        "Let's trim it gently to $span and reassess after.",
                        "I can spot you $span right now for the errand.",
                        "Keeping it tidy with $span on $appName.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "I can do $span.",
                        "Too long. $span is plenty for that.",
                        "Trimmed to $span. Get it done.",
                        "You don't need that long. $span.",
                        "Cap is $span right now.",
                        "$span max for a quick errand.",
                        "Shorter is better. $span.",
                        "No. $span is enough.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Bold ask! I'll meet you at $span.",
                        "Let's trim that to $span and see how it goes.",
                        "Whoa there — how about $span to start?",
                        "Speedrun rules: $span on the clock!",
                        "Counter-offer: $span and you keep your streak clean.",
                        "Tightening the timer to $span — go be quick!",
                        "I like the confidence, but $span fits better.",
                        "Trimming the fluff down to $span!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "A bit ambitious for a quick errand. I can do $span.",
                        "Let's keep the cameo short — $span.",
                        "That's a feature film length for a quick task. $span.",
                        "Editing that down to $span for pacing.",
                        "I admire the optimism. Countering with $span.",
                        "Even errands deserve tight editing. $span.",
                        "Let's avoid the director's cut today — $span.",
                        "Downsizing the pass to $span. You'll thank me later.",
                    )
                }
            }
        val msg = pick(lastAiText, recentAiTexts, (situationReplies + baseReplies).distinct())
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
        situation: SituationTag,
        lastAiText: String?,
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        if (isFocusBlockActive) {
            val msg = pick(
                lastAiText,
                recentAiTexts,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "You're still in your focus window. Take 20 seconds and decide.",
                        "Your focus timer is still active — pause for 20 seconds first.",
                        "Almost there! Give it 20 seconds before breaking focus.",
                        "Take a quick breath for 20 seconds. Do you really want to pause now?",
                        "You're mid-session right now. Let's wait 20 seconds before switching.",
                        "Try resting your eyes for 20 seconds instead of opening $appName.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Focus timer is running. Pause for 20 seconds first.",
                        "Mid-block. Wait 20 seconds before you bail.",
                        "Timer's still live. 20 seconds to reconsider.",
                        "Finish the block first. Cooling off for 20 seconds.",
                        "Focus active. Give it 20 seconds.",
                        "Not mid-session. Wait 20 seconds.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Sneaking a break mid-session? Give it 20 seconds.",
                        "Ooh, caught mid-focus! 20-second pit-stop check.",
                        "Your focus timer is giving you the side-eye. Wait 20 seconds!",
                        "Plot twist: timer's still ticking! Chill for 20 seconds first.",
                        "Hold the confetti — still focusing! 20-second breather.",
                        "Nice try, escape artist. 20 seconds on the clock.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "The timer's watching. Take 20 seconds to reconsider.",
                        "An intermission during the focus act? Wait 20 seconds.",
                        "Bold time to ask for recess. Cooling off for 20 seconds.",
                        "Your focus block filed a complaint. Give it 20 seconds.",
                        "Technically the whistle hasn't blown yet. 20 seconds.",
                        "Recharging mid-sprint is a bold strategy. Pause 20 seconds.",
                    )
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
        val situationReplies = GatekeeperKnowledgeBase.situationBreakReplies(situation, appName, span)
        val baseReplies = when (personality) {
            GatekeeperPersonality.GENTLE -> listOf(
                "A real break helps. Enjoy $span.",
                "Rest up — here's $span for $appName.",
                "You earned a breather. Take $span.",
                "Unwind for $span, then come back refreshed.",
                "Go easy on yourself for $span. Enjoy the pause.",
                "Sounds like a well-timed reset. Here's $span.",
                "Step back and recharge — $span unlocked.",
                "Good call taking a proper break. $span.",
            )
            GatekeeperPersonality.BLUNT -> listOf(
                "Take $span. Don't stretch it.",
                "Fine. $span break.",
                "Earned. $span on $appName.",
                "Rest for $span, then back to it.",
                "$span break. Stop when the bell rings.",
                "Enjoy $span. Don't turn it into an hour.",
                "Fair. $span.",
                "Recharge for $span. Clock starts now.",
            )
            GatekeeperPersonality.PLAYFUL -> listOf(
                "Break mode unlocked: $span!",
                "Recharge for $span, then bounce back.",
                "Halftime! Enjoy $span on $appName.",
                "Treat yourself to $span — no guilt, just vibes!",
                "Battery recharge pass: $span. Go unwind!",
                "You earned it — $span of certified chill time!",
                "Intermission granted! $span on the clock.",
                "Kick back for $span, then back in the game!",
            )
            GatekeeperPersonality.WITTY -> listOf(
                "Scheduled sanity break: $span.",
                "Enjoy your $span recess.",
                "Officially endorsed procrastination-free rest: $span.",
                "A strategic pause for $span. Try not to adopt a feed.",
                "Even productivity needs commercials. $span.",
                "Taking a break on purpose — love the novelty. $span.",
                "Mandated maintenance window: $span.",
                "Enjoy $span of guilt-free downtime.",
            )
        }
        val msg = pick(lastAiText, recentAiTexts, (situationReplies + baseReplies).distinct())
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
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        val target = requestedMins ?: (lastOfferedPass + 10).coerceAtMost(60)
        val hasPurposefulReason = containsAnyKeyword(lower, STUDY_WORK_KEYWORDS) ||
            containsAnyKeyword(lower, URGENT_KEYWORDS)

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
            recentAiTexts,
            when {
                counter >= target -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sure, $span works.",
                        "Okay, I can give you $span.",
                        "Alright, let's do $span on $appName.",
                        "Fair point — $span unlocked.",
                        "I trust you on this one. $span.",
                        "Sounds reasonable. Here's $span.",
                        "Sure thing — take $span.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Fine. $span.",
                        "Done. $span.",
                        "Alright. $span on $appName.",
                        "Agreed. $span.",
                        "Fair enough. $span.",
                        "Granted. $span.",
                        "You win this one. $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Deal — $span it is!",
                        "You got it: $span.",
                        "Sold! $span on the clock!",
                        "Handshake deal: $span on $appName.",
                        "Fair bargain — $span unlocked!",
                        "Alright, smooth talker, $span it is!",
                        "Boom, bumped to $span!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Fair argument. $span.",
                        "Alright, lawyer — $span.",
                        "Case closed in your favor: $span.",
                        "Solid negotiation skills. $span.",
                        "I'll sign off on $span this time.",
                        "Persuasive closing statement. $span.",
                        "Gavel drops: $span granted.",
                    )
                }
                counter > lastOfferedPass -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "I can do $span.",
                        "Meet me halfway at $span?",
                        "How about we compromise at $span?",
                        "I can stretch it a little to $span.",
                        "Let's settle on $span — still gives you breathing room.",
                        "I can bump it up to $span for you.",
                        "Middle ground sounds fair: $span on $appName.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "I can do $span.",
                        "No, $span max.",
                        "Best I'll offer is $span.",
                        "Meet in the middle: $span.",
                        "$span. Take it or leave it.",
                        "Not that much. $span.",
                        "Countering with $span.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Best I can swing is $span!",
                        "How about we split it at $span?",
                        "Haggling accepted — final offer: $span!",
                        "Ooh, tough negotiator! Let's do $span.",
                        "I'll raise the bid to $span — deal?",
                        "Bumping it to $span, no extras!",
                        "Halfway high-five at $span!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Nice try. I can do $span.",
                        "Let's negotiate like pros: $span.",
                        "The bazaar stays open — counter-offer is $span.",
                        "I respect the hustle, so here's $span.",
                        "Splitting the difference with diplomatic grace: $span.",
                        "We'll call it a gentleman's agreement at $span.",
                        "Not quite the whole cake — here's a $span slice.",
                    )
                }
                else -> when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Let's stick with $span for now.",
                        "I think $span is enough to start.",
                        "I'll hold at $span — we can revisit when it ends.",
                        "Keeping it steady at $span for your own flow.",
                        "Let's try $span first and see if you actually need more.",
                        "Staying at $span on $appName for now.",
                        "I'm going to keep it at $span — you've got this.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Sticking with $span.",
                        "No. $span.",
                        "Offer stands at $span.",
                        "Not budging. $span.",
                        "$span is final.",
                        "That's a no. $span.",
                        "Still $span. Use it.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Holding firm at $span for now!",
                        "Let's keep it at $span first.",
                        "Nice charm offensive — still $span!",
                        "The timer refuses to budge past $span!",
                        "Zero wiggle room left: $span stands!",
                        "Denied the upgrade, keeping $span!",
                        "Try again after $span — you might be done by then!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Nice pitch. Still $span.",
                        "Denied — $span stands.",
                        "A valiant appeal, overruled. $span.",
                        "The board has reviewed your plea: still $span.",
                        "I'm flattered you asked twice. Still $span.",
                        "My final offer remains stubbornly at $span.",
                        "Points for persistence; pass stays at $span.",
                    )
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
        situation: SituationTag,
        usedMinutesToday: Int?,
        dailyLimitMinutes: Int?,
        overDailyLimit: Boolean,
        lateNight: Boolean,
        lastAiText: String?,
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        val isHardRejectPhrase = containsAnyKeyword(lower, HARD_REJECT_KEYWORDS)
        val isSleepCraving = situation == SituationTag.BEDTIME_SLEEP ||
            listOf("sleep", "insomnia", "midnight", "late night", "bed", "1am", "2am", "3am", "4am", "wide awake").any { lower.contains(it) }
        val shouldReject = isFocusBlockActive ||
            overDailyLimit ||
            isSleepCraving ||
            (lateNight && (isHardRejectPhrase || strictness >= 2)) ||
            (strictness >= 2 && isHardRejectPhrase) ||
            strictness >= 3 ||
            (usedMinutesToday != null && usedMinutesToday >= 30)

        if (strictness <= 1 && !isFocusBlockActive && !overDailyLimit && !isSleepCraving) {
            val mins = (requestedMins ?: 10).coerceIn(5, 15)
            val msg = pick(
                lastAiText,
                recentAiTexts,
                listOf(
                    "I'll give you $mins min on $appName — just check yourself when it's up.",
                    "Relaxed mode: $mins min on $appName. Don't lose track of time.",
                    "Here's $mins min — enjoy lightly and wrap up on time.",
                    "Alright, $mins min on $appName. You're in the driver's seat.",
                    "Go easy — $mins min unlocked for $appName.",
                    "Fair enough on light mode: $mins min.",
                ),
            )
            return GatekeeperAiResult(GatekeeperDecision.PASS, msg, mins, 0, "", "")
        }

        if (shouldReject) {
            return buildHoldResult(
                appName = appName,
                lower = lower,
                personality = personality,
                category = category,
                situation = situation,
                overDailyLimit = overDailyLimit,
                dailyLimitMinutes = dailyLimitMinutes,
                lateNight = lateNight,
                isPushback = false,
                lastAiText = lastAiText,
                recentAiTexts = recentAiTexts,
            )
        }

        val waitSecs = if (usedMinutesToday != null && usedMinutesToday >= 20) 30 else 20
        val msg = pick(
            lastAiText,
            recentAiTexts,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "Take $waitSecs seconds, then tell me if you still want $appName.",
                    "Pause for a breath first. What are you actually looking for?",
                    "Give yourself $waitSecs quiet seconds before jumping in.",
                    "Let's slow down for $waitSecs seconds — still worth opening?",
                    "Notice the urge for $waitSecs seconds, then decide calmly.",
                    "Check in with yourself for $waitSecs seconds first.",
                    "No rush. Sit with it for $waitSecs seconds and see how you feel.",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Give it $waitSecs seconds before you scroll.",
                    "Wait $waitSecs seconds. Still want it after?",
                    "Hold on. $waitSecs seconds of silence first.",
                    "Stop and think for $waitSecs seconds.",
                    "Cool off for $waitSecs seconds. Then decide.",
                    "Is it worth it? Wait $waitSecs seconds.",
                    "Pause $waitSecs seconds. Autopilot off.",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Quick $waitSecs-second vibe check before we open $appName!",
                    "Hold tight $waitSecs seconds — still sure?",
                    "Speed bump! $waitSecs seconds to check if you're just bored.",
                    "Plot twist: mandatory $waitSecs-second stretch break first!",
                    "Loading screen: $waitSecs seconds. Do you really wanna enter?",
                    "Freeze! $waitSecs-second impulse check!",
                    "Give your thumb a $waitSecs-second timeout!",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Autopilot detected. Cooling off for $waitSecs seconds.",
                    "Let boredom sit for $waitSecs seconds first.",
                    "Mandatory $waitSecs-second pause to let your prefrontal cortex catch up.",
                    "Dopamine check at the door — $waitSecs seconds.",
                    "If it still matters in $waitSecs seconds, we'll talk.",
                    "Intercepting a muscle-memory tap. $waitSecs seconds.",
                    "Taking the scenic pause: $waitSecs seconds.",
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
        situation: SituationTag,
        overDailyLimit: Boolean,
        dailyLimitMinutes: Int?,
        lateNight: Boolean,
        isPushback: Boolean,
        lastAiText: String?,
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        val mentionsSleep = situation == SituationTag.BEDTIME_SLEEP ||
            listOf("sleep", "insomnia", "bed", "midnight", "late night", "1am", "2am", "3am", "4am", "awake").any { lower.contains(it) }
        val mentionsReels = situation == SituationTag.REELS_SHORTS ||
            listOf("reel", "short", "tiktok", "tik tok", "fyp", "scroll", "doomscroll", "explore").any { lower.contains(it) }
        val clock = currentClockLabel()
        val dailyLimitLabel = dailyLimitMinutes?.takeIf { it > 0 }?.let { formatFriendlySpan(it) }
        val situationHolds = GatekeeperKnowledgeBase.situationHoldReplies(
            tag = situation,
            category = category,
            appName = appName,
            clock = clock,
            dailyLimitLabel = dailyLimitLabel,
            personality = personality,
        )

        val msg = when {
            mentionsSleep || (lateNight && !overDailyLimit) -> pick(
                lastAiText,
                recentAiTexts,
                (GatekeeperKnowledgeBase.situationHoldReplies(
                    tag = SituationTag.BEDTIME_SLEEP,
                    category = category,
                    appName = appName,
                    clock = clock,
                    dailyLimitLabel = dailyLimitLabel,
                    personality = personality,
                ) + listOf(
                    "It\u2019s $clock, and you wanted an earlier bedtime.",
                    "It\u2019s $clock \u2014 scrolling won\u2019t help you fall asleep. Not right now.",
                    "Save $appName for tomorrow morning. It\u2019s already $clock.",
                    "Past bedtime at $clock. Your brain needs quiet, not a feed.",
                    "It\u2019s $clock — tomorrow you will thank yourself for sleeping instead.",
                    "Late night holds are non-negotiable. $appName stays off until morning.",
                    "Nothing on $appName at $clock is worth wrecking tomorrow's energy.",
                    "Screen off time — it\u2019s $clock. Save it for tomorrow.",
                    "Holding off for bedtime. Rest beats scrolling every single night.",
                )).distinct(),
            )
            isPushback -> pick(
                lastAiText,
                recentAiTexts,
                when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Still a hold for now. Give it a few minutes, or tell me if it\u2019s truly urgent.",
                        "I know it\u2019s tempting, but let\u2019s sit this one out.",
                        "Holding gently — unless something urgent came up, $appName stays closed for now.",
                        "I hear you, really. Still a no right now so you don\u2019t lose momentum.",
                        "Let\u2019s hold off a little longer. Take a breath and let the urge fade.",
                        "Not right now — I\u2019m holding this boundary for you.",
                        "Still a no for now. Come back if you have a specific, real need.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Still no. Holding firm on $appName.",
                        "That doesn\u2019t change it. Not right now.",
                        "Hard pass. Standing firm.",
                        "No pass right now. Asking twice won\u2019t unlock it.",
                        "Gate stays shut on $appName.",
                        "Firm no. Give me a real reason or move on.",
                        "Holding. Save it for later.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Nice try, still holding the line! $appName stays closed for now.",
                        "No sneaking past the gate today \u2014 give it a breather.",
                        "Puppy eyes won\u2019t work here — still a no on $appName!",
                        "Plot armor activated! Holding firm on $appName.",
                        "No dice! $appName stays locked until you bring a real quest.",
                        "Double-down denied — gate stays shut for now!",
                        "Persistent! Still holding off on this one.",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "A persuasive plea, still a hold. Give me something real or rest up.",
                        "Holding my ground on this one. Not right now.",
                        "I admire the commitment to the appeal. Still a no.",
                        "The Supreme Court of Focus upholds the ruling: closed for now.",
                        "Your lobbying budget is impressive, yet the gate stays shut.",
                        "Still a no — my stubbornness is a feature, not a bug.",
                        "Not worth it, not right now. Standing firm on $appName.",
                    )
                },
            )
            overDailyLimit && mentionsReels -> pick(
                lastAiText,
                recentAiTexts,
                (listOf(
                    "You already hit your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} limit on $appName. Reels can wait.",
                    "Not right now \u2014 you\u2019re past your daily timer, and mindless scrolling isn\u2019t worth extending it.",
                    "That\u2019s a scroll trap after your limit. Holding on $appName for now.",
                    "Daily limit reached — no bonus reels pass today. Save it for tomorrow.",
                    "You\u2019re past your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} timer today. Reels stay locked.",
                    "Already hit your limit on $appName. Tomorrow gives you a fresh slate.",
                    "Scroll spiral blocked — you\u2019re already past your daily limit.",
                ) + situationHolds).distinct(),
            )
            overDailyLimit -> pick(
                lastAiText,
                recentAiTexts,
                (listOf(
                    "You\u2019ve already hit your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} timer today. Not right now.",
                    "Daily limit reached on $appName \u2014 holding unless you have a specific need.",
                    "You\u2019re past your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} daily limit. Save it for tomorrow.",
                    "Already hit your timer today — $appName stays closed for now.",
                    "Past your daily limit on $appName. Let\u2019s call it a day on this one.",
                    "You\u2019ve used your ${formatFriendlySpan(dailyLimitMinutes ?: 0)} today. Holding the line unless it\u2019s urgent.",
                    "Daily limit is up — take a break from $appName until tomorrow.",
                ) + situationHolds).distinct(),
            )
            situation in listOf(
                SituationTag.STALKING_DRAMA,
                SituationTag.IMPULSE_SHOPPING,
                SituationTag.GAMING_MATCH,
                SituationTag.PROCRASTINATION,
                SituationTag.NEWS_DOOMSCROLL,
            ) -> pick(
                lastAiText,
                recentAiTexts,
                situationHolds.distinct(),
            )
            mentionsReels -> pick(
                lastAiText,
                recentAiTexts,
                (GatekeeperKnowledgeBase.situationHoldReplies(
                    tag = SituationTag.REELS_SHORTS,
                    category = category,
                    appName = appName,
                    clock = clock,
                    dailyLimitLabel = dailyLimitLabel,
                    personality = personality,
                ) + when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like a scroll spiral. Let\u2019s skip $appName for now.",
                        "Reels always turn into more than ten minutes. Holding on this one.",
                        "Short feeds pull focus fast. Let\u2019s hold off on $appName for a bit.",
                        "Not right now \u2014 let\u2019s save your attention for something you\u2019ll enjoy more.",
                        "Let\u2019s skip the endless feed right now. Your mind will feel clearer.",
                        "Holding gently — reels are designed to keep you longer than you planned.",
                        "Let\u2019s sit this one out and skip $appName for now.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "That\u2019s a scroll trap. Holding on $appName.",
                        "No reels pass right now. Not worth it.",
                        "Hard pass on endless scrolling. $appName stays closed for now.",
                        "Skip the feed. Not right now.",
                        "Holding. Short-form clips eat your whole hour.",
                        "Firm no on reels. Go do something real.",
                        "Gate stays shut for mindless scrolling.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Caught the scroll monster early! Let\u2019s skip $appName.",
                        "Ten minutes of reels? We both know that\u2019s a trap. Holding.",
                        "No dice! Not feeding the scroll monster today.",
                        "Dodged a 45-minute black hole! $appName stays closed for now.",
                        "Swipe denied — save it for later and protect your vibe!",
                        "Nice try, algorithm! Holding off on $appName.",
                        "Scroll trap spotted from a mile away. Gate stays shut!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Points for honesty. Still a no for endless scrolling.",
                        "Your future self just thanked me for holding on $appName.",
                        "A 30-second clip rarely ends at 30 seconds. Hard pass.",
                        "Protecting you from the infinite swipe casino. Not right now.",
                        "Reels promise a break and steal an hour. Holding off.",
                        "Consider your attention span officially defended. Blocking this.",
                        "Zero nutritional value in that feed. Save it for never, or at least tomorrow.",
                    )
                }).distinct(),
            )
            else -> pick(
                lastAiText,
                recentAiTexts,
                (situationHolds + when (personality) {
                    GatekeeperPersonality.GENTLE -> listOf(
                        "Sounds like autopilot right now. Let\u2019s skip $appName for a bit.",
                        "Honesty counts \u2014 let\u2019s hold off while boredom passes.",
                        "Not right now. Let\u2019s give your brain a real break instead.",
                        "Boredom feels loud for a minute, then fades. Holding on $appName.",
                        "Let\u2019s sit this one out and reset away from the screen.",
                        "Take a break from $appName for a little while — you won\u2019t miss much.",
                        "Saving your energy for something better. Holding off for now.",
                    )
                    GatekeeperPersonality.BLUNT -> listOf(
                        "Not worth it right now. Stay off $appName.",
                        "Holding on this one. Give it a minute.",
                        "Firm no. Boredom isn\u2019t a reason.",
                        "Hard pass. Close it and reset.",
                        "Gate stays shut on $appName. Not right now.",
                        "Standing firm. Save it for when you have a purpose.",
                        "No pass right now. Go do something else.",
                    )
                    GatekeeperPersonality.PLAYFUL -> listOf(
                        "Nope \u2014 not handing over the keys to boredom today.",
                        "Let\u2019s skip $appName and give your brain a real break.",
                        "Autopilot foiled! $appName stays closed for now.",
                        "Boredom alert — deploying shield! Holding off on $appName.",
                        "No dice! Go stretch, grab water, or stare at a wall dramatically.",
                        "Not today, urge monster! Gate stays shut.",
                        "Denied with love — save it for later!",
                    )
                    GatekeeperPersonality.WITTY -> listOf(
                        "Points for honesty. Still a no for $appName.",
                        "Your future self just thanked me for blocking this.",
                        "Habit isn\u2019t a compelling legal defense. Holding off.",
                        "I\u2019m guarding your afternoon from a vibe ambush. Not right now.",
                        "Curiosity killed the focus block. Holding on $appName.",
                        "A noble confession, still a firm no.",
                        "Refusing to sponsor an aimless detour. Closed for now.",
                    )
                }).distinct(),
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
        recentAiTexts: Set<String>,
    ): GatekeeperAiResult {
        if (strictness == 1 && !isFocusBlockActive && requestedMins != null) {
            val mins = requestedMins.coerceIn(5, 30)
            val msg = pick(
                lastAiText,
                recentAiTexts,
                listOf(
                    "Alright, $mins min for $appName.",
                    "Relaxed mode: $mins min on $appName. Have at it.",
                    "Sure, take $mins min on $appName.",
                    "Here's $mins min — keep an eye on the clock.",
                ),
            )
            return GatekeeperAiResult(GatekeeperDecision.PASS, msg, mins, 0, "", "")
        }
        val waitSecs = if (strictness >= 4) 25 else 15
        val msg = pick(
            lastAiText,
            recentAiTexts,
            when (personality) {
                GatekeeperPersonality.GENTLE -> listOf(
                    "Tell me what you need on $appName and how long.",
                    "Take $waitSecs seconds — what are you opening $appName for?",
                    "Give me a quick hint — what's the plan for $appName?",
                    "What are you hoping to do on $appName, and for how many minutes?",
                    "Help me understand — why $appName right now?",
                    "Share your goal for $appName and I'll sort out a pass.",
                    "Just a line or two: what do you need in $appName?",
                )
                GatekeeperPersonality.BLUNT -> listOf(
                    "Be specific. Why $appName, and for how long?",
                    "Give me a real reason and a time.",
                    "Too vague. Purpose and minutes?",
                    "Spell it out. What are you doing in $appName?",
                    "One clear reason, one clear time limit.",
                    "Not enough info. Why now?",
                    "Name the task and how long you need.",
                )
                GatekeeperPersonality.PLAYFUL -> listOf(
                    "Give me the pitch! Why $appName and how many minutes?",
                    "What's the mission in $appName today?",
                    "Password please — what's the actual quest and how long?",
                    "Don't leave me guessing! Tell me why $appName and your ETA.",
                    "Sell me on it! One line about what you need in $appName.",
                    "Spy check: state your mission and timer!",
                    "Drop the details and we'll see about a pass!",
                )
                GatekeeperPersonality.WITTY -> listOf(
                    "Gonna need a bit more than that. Purpose and minutes?",
                    "Mystery reasons don't unlock tickets. What's the plan?",
                    "A little short on plot. Why $appName, and for how long?",
                    "Intriguing minimalism, zero details. Try again with a reason.",
                    "The gate runs on specifics, not vibes. What's the goal?",
                    "Give me a headline and a runtime for $appName.",
                    "Needs a stronger opening act. Why are we opening $appName?",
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

    private fun pick(
        lastAiText: String?,
        recentAiTexts: Set<String>,
        options: List<String>,
    ): String {
        if (options.isEmpty()) return "Take a breath first."
        if (options.size == 1) return options[0]
        val unseen = options.filterNot { it in recentAiTexts || it == lastAiText }
        val pool = when {
            unseen.isNotEmpty() -> unseen
            else -> options.filterNot { it == lastAiText }.ifEmpty { options }
        }
        return pool[Random.nextInt(pool.size)]
    }
}
