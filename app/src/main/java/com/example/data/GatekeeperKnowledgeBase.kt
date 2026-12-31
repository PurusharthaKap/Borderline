package com.example.data

/**
 * Rich on-device keyword, app-category, and situation-aware reply database for Borderline Gatekeeper.
 * Separated from LocalGatekeeperEngine to keep both modules concise and maintainable.
 */
object GatekeeperKnowledgeBase {

    enum class AppCategory {
        VIDEO, SOCIAL, MESSAGING, PRODUCTIVITY, GAMES, SHOPPING, NEWS, GENERAL
    }

    enum class SituationTag {
        MEDICAL_SAFETY,
        AUTH_BANKING,
        TRAVEL_TRANSIT,
        FAMILY,
        WORK_CRISIS,
        HOME_EMERGENCY,
        EXAM_STUDY,
        WORK_CODE,
        CREATIVE_WORK,
        SOCIAL_REPLY,
        LOGISTICS_ERRAND,
        HEALTH_FITNESS,
        MEAL_BREAK,
        COMMUTE,
        EARNED_BREAK,
        REELS_SHORTS,
        BEDTIME_SLEEP,
        PROCRASTINATION,
        STALKING_DRAMA,
        IMPULSE_SHOPPING,
        GAMING_MATCH,
        NEWS_DOOMSCROLL,
        PASSIVE_ENTERTAINMENT,
        GENERAL,
    }

    val EXTRA_URGENT_KEYWORDS = listOf(
        // Home, weather, safety & civic emergencies
        "smoke", "smoke alarm", "carbon monoxide", "co detector", "short circuit", "spark",
        "live wire", "fuse box", "breaker tripped", "no electricity", "power cut", "heating out",
        "ac broken", "gas smell", "leaking roof", "tree fell", "car alarm", "burglar", "break in",
        "intruder", "stranded outside", "lost wallet", "lost phone", "find my phone", "stolen",
        "mugged", "harassment", "unsafe", "emergency exit", "shelter", "tornado", "hurricane",
        "wildfire", "heatwave", "blizzard", "landslide", "tsunami", "missing person", "missing pet",
        "dog escaped", "cat missing", "lost keys", "flat battery", "dead battery", "jumpstart",
        // Extended medical & mental wellness
        "anaphylaxis", "seizure", "concussion", "stitches", "sprain", "dislocated", "high fever",
        "food poisoning", "dehydration", "vomiting", "fainting", "shortness of breath", "oxygen",
        "diabetic", "blood sugar", "insulin", "bp monitor", "blood pressure", "heart rate",
        "pediatrician", "obgyn", "urgent care", "triage", "telehealth", "nurse line", "therapist emergency",
        "blood bank", "donate blood", "organ", "mri", "x-ray", "ct scan", "ultrasound", "biopsy",
        "discharge", "ward", "icu", "check on patient", "medicine refill", "emergency refill",
        // Extended banking, crypto, tax & work-critical
        "upi pin", "cvv", "one time password", "mfa", "sso", "magic link", "reset password",
        "security key", "recovery code", "account recovery", "sim swap", "phishing", "dispute",
        "frozen account", "declined card", "wire deadline", "payroll cutoff", "invoice overdue",
        "eviction", "notice period", "court hearing", "subpoena", "jury duty", "visa appointment",
        "embassy call", "biometrics", "immigration alert", "exam hall", "roll number", "submission closing",
        "portal closing", "assignment due", "final upload", "deploy broken", "rollback prod",
        "zero day", "data loss", "database down", "ssl expired", "dns down", "ddos", "incident bridge",
        "war room", "major outage", "customer escalation", "sla breach", "security incident",
        // Transit, flights & pickup
        "diverted flight", "rebook flight", "standby", "baggage claim", "lost passport",
        "check in closing", "boarding now", "last call", "gate closing", "platform change",
        "shuttle", "carpool", "designated driver", "stuck in traffic", "detour", "road closed",
        "accident ahead", "ambulance route", "pick up kid", "daycare closing", "school pickup",
        "elder care", "caretaker", "gate code", "building entry", "intercom buzzing", "courier outside",
        "swiggy driver", "zomato driver", "uber driver", "lyft driver", "ola driver", "doordash driver",
    )

    val EXTRA_STUDY_WORK_KEYWORDS = listOf(
        // Deeper computer science & engineering
        "compiler", "operating system", "concurrency", "multithreading", "coroutines", "async",
        "websocket", "grpc", "microservices", "distributed systems", "load balancer", "caching",
        "indexing", "sharding", "normalization", "transactions", "big o", "recursion", "dynamic programming",
        "graph theory", "trees", "linked list", "hashmap", "binary search", "sorting", "heap",
        "trie", "regex", "unit testing", "integration test", "espresso", "robolectric", "junit",
        "mockito", "gradle", "maven", "webpack", "vite", "storybook", "eslint", "prettier",
        "github actions", "jenkins", "terraform plan", "helm", "prometheus", "grafana", "sentry",
        "oauth", "jwt", "encryption", "hashing", "tls", "penetration testing", "ctf", "wireshark",
        "arduino", "raspberry pi", "fpga", "vhdl", "verilog", "matlab", "simulink", "ros", "robotics",
        "pcb", "circuit", "soldering", "embedded", "firmware", "shader", "opengl", "vulkan", "unity",
        "unreal engine", "godot", "jupyter", "colab", "hugging face", "fine tuning", "rag", "prompt engineering",
        "scikit", "xgboost", "matplotlib", "seaborn", "spark", "kafka", "airflow", "dbt", "snowflake",
        "bigquery", "power query", "macros", "apps script", "automation", "zapier", "make.com",
        // Deeper academics & sciences
        "organic chemistry", "stoichiometry", "molarity", "periodic table", "spectroscopy",
        "astrophysics", "optics", "acoustics", "fluid mechanics", "statics", "dynamics",
        "control systems", "signal processing", "fourier", "laplace", "matrix", "eigenvalue",
        "vectors", "topology", "number theory", "combinatorics", "econometrics", "game theory",
        "cell biology", "molecular", "evolution", "ecology", "botany", "zoology", "immunology",
        "neuroscience", "pathology", "epidemiology", "nutrition science", "kinesiology",
        "archaeology", "anthropology", "linguistics", "rhetoric", "literary analysis", "world history",
        "modern history", "ancient history", "jurisprudence", "tort law", "contract law", "corporate law",
        "balance sheet", "income statement", "cash flow", "valuation", "dcf", "derivatives",
        "macro", "micro", "supply and demand", "fiscal policy", "monetary policy", "urban planning",
        // Writing, research & career craft
        "literature review", "methodology", "hypothesis", "data collection", "spss", "stata", "r studio",
        "latex", "overleaf", "zotero", "mendeley", "endnote", "citation", "apa", "mla", "chicago style",
        "proofread", "proofreading", "drafting", "outline", "whitepaper", "grant proposal", "policy brief",
        "technical writing", "release notes", "api docs", "architecture doc", "design doc", "user research",
        "usability test", "wireframing", "design system", "accessibility audit", "wcag", "motion design",
        "sound design", "storyboard", "script writing", "screenplay", "color grading", "podcast edit",
        "mock interview", "behavioral interview", "leetcode hard", "system design prep", "case prep",
        "salary negotiation", "networking email", "cold email", "follow up email", "reference check",
        "onboarding doc", "handbook", "sop", "playbook", "client deck", "board deck", "budget sheet",
        "forecast model", "competitor analysis", "market research", "swot", "quarterly review",
        "retrospective", "product brief", "ticket triage", "bug triage", "pr review", "code walkthrough",
        // Exam prep & skill building
        "flashcard", "spaced repetition", "pomodoro", "active recall", "past questions", "sample paper",
        "syllabus check", "study plan", "revision notes", "formula sheet", "cheat sheet", "theorem",
        "derivation", "proof", "lab manual", "experiment", "field notes", "journal club", "viva",
        "oral exam", "defense", "capstone", "hackathon", "competition prep", "olympiad", "spelling bee",
        "debating", "mun", "model un", "public speaking", "typing practice", "speed reading",
        "chess puzzle", "chess opening", "music theory", "ear training", "sight reading", "calligraphy",
        "sketching tutorial", "perspective drawing", "portrait study", "oil painting", "watercolor",
    )

    val EXTRA_PRACTICAL_KEYWORDS = listOf(
        // Everyday logistics & coordination
        "confirm time", "confirm address", "share pin", "send location", "send link", "send file",
        "send pdf", "send screenshot", "send receipt", "send photo", "send video", "send contact",
        "send email", "check inbox", "check email", "check message", "check dm", "check reply",
        "reply mom", "reply dad", "reply boss", "reply client", "reply friend", "reply teacher",
        "reply professor", "reply landlord", "group project", "study chat", "class group",
        "family group", "work chat", "event details", "party details", "wedding invite",
        "baby shower", "dinner plan", "lunch plan", "coffee plan", "hangout plan", "carpool plan",
        "split the bill", "who owes", "pay rent", "utility bill", "phone bill", "recharge",
        "mobile recharge", "data pack", "broadband bill", "property tax", "registration fee",
        // Errands, food, home & maintenance
        "dinner recipe", "lunch recipe", "breakfast recipe", "how to cook", "substitute for",
        "oven temp", "air fryer", "instant pot", "slow cooker", "marinate", "seasoning", "dough",
        "grocery run", "shopping checklist", "pharmacy pickup", "hardware store", "ikea",
        "furniture assembly", "wall mount", "fix sink", "fix faucet", "unclog", "stain removal",
        "laundry symbol", "ironing", "sewing", "hemming", "appliance manual", "error code",
        "printer setup", "bluetooth pair", "tv remote", "router reset", "modem", "ethernet",
        "oil change", "tire pressure", "windshield wiper", "car wash", "mechanic", "brake pad",
        "jump cable", "bike repair", "flat patch", "chain lube", "plant disease", "repotting",
        "dog training", "cat food", "litter box", "vet visit", "pet medicine", "grooming",
        // Travel, bookings & admin
        "check in", "seat selection", "baggage weight", "packing list", "weather in", "timezone",
        "time zone", "currency convert", "visa status", "ticket pdf", "e-ticket", "seat map",
        "terminal map", "metro route", "bus route", "train platform", "ferry", "shuttle time",
        "rental car", "hotel check in", "checkout time", "late checkout", "airbnb code", "keybox",
        "lockbox", "museum hours", "store hours", "pharmacy hours", "clinic hours", "parking spot",
        "meter", "toll", "passport photo", "notary", "post office", "shipping label", "pickup code",
        "locker code", "order number", "tracking number", "return label", "drop off package",
        // Health, fitness & self-care
        "form check", "squat form", "deadlift form", "bench form", "pushup form", "pullup",
        "mobility routine", "foam roll", "back pain stretch", "neck stretch", "posture",
        "physical therapy", "rehab", "injury stretch", "interval timer", "hiit", "couch to 5k",
        "marathon plan", "half marathon", "swimming drill", "breathing exercise", "box breathing",
        "sleep hygiene", "hydration", "electrolytes", "meal plan", "macro check", "fiber",
        "haircut", "skincare", "sunscreen", "laundry pickup", "doctor note", "sick leave",
        // Music, creative utility & reference
        "guitar tab", "guitar chord", "piano sheet", "drum groove", "ukulele", "bass line",
        "backing track", "karaoke", "song lyrics", "pronunciation", "how to pronounce",
        "meaning of", "synonym", "definition", "spell", "grammar check", "translate to",
        "news summary", "stock price", "exchange rate", "interest rate", "mortgage calculator",
        "loan calculator", "tax bracket", "calendar invite", "reschedule meeting", "book slot",
    )

    val EXTRA_BREAK_KEYWORDS = listOf(
        "post workout", "post exam", "post class", "post meeting", "post call", "post shift",
        "just finished", "wrapped my task", "cleared my inbox", "submitted assignment",
        "turned in", "pushed my code", "merged my pr", "cleaned the house", "did the dishes",
        "folded laundry", "vacuumed", "ran errands", "walked the dog", "cooked dinner",
        "sunday chill", "weekend morning", "weekend afternoon", "weekend evening", "saturday night",
        "lazy sunday", "after dinner", "after lunch", "midday break", "afternoon tea", "chai break",
        "coffee time", "tea time", "smoothie", "iced coffee", "boba", "snack break", "fruit break",
        "fresh air", "outside break", "park bench", "balcony break", "porch", "lobby wait",
        "clinic wait", "dentist wait", "salon wait", "barber wait", "car wash wait", "pharmacy wait",
        "bus stop", "train ride", "subway ride", "ferry ride", "road trip passenger", "flight wait",
        "gate wait", "boarding wait", "uber ride", "cab ride", "passenger seat", "rest stop",
        "wind down music", "evening music", "rain noise", "sleep sounds", "ocean waves",
        "classical music", "jazz playlist", "acoustic", "piano playlist", "instrumental mix",
        "cozy playlist", "calm music", "focus playlist", "deep focus music", "synthwave",
        "earned rest", "intentional break", "mindful break", "conscious break", "planned break",
        "timed break", "scheduled break", "ten minute rest", "fifteen minute rest", "lunch hour",
    )

    val EXTRA_MINDLESS_KEYWORDS = listOf(
        // Short-form & endless scroll variants
        "watch reels", "some reels", "few reels", "couple reels", "quick reels", "more reels",
        "watch shorts", "some shorts", "few shorts", "couple shorts", "quick shorts", "more shorts",
        "scroll tiktok", "watch tiktok", "some tiktok", "on fyp", "browse explore", "browse feed",
        "refresh timeline", "scroll reddit", "browse reddit", "reddit rabbit hole", "front page",
        "all tab", "popular tab", "top posts", "new tab", "infinite feed", "endless feed",
        "endless videos", "autoplay queue", "up next", "down a hole", "youtube hole", "wiki hole",
        "snap maps", "watch spotlight", "public stories", "discover tab", "suggested posts",
        "reels tab", "shorts tab", "for you tab", "following tab", "reels break", "doom scrolling",
        // Drama, gossip, parasocial & outrage
        "comment fight", "argument", "clapback", "exposed", "drama video", "commentary drama",
        "celebrity gossip", "influencer drama", "snark", "snark sub", "tea channel", "gossip page",
        "rumors", "blind item", "controversy", "cancel", "cancelled", "callout", "receipts drama",
        "subtweet", "quote tweet", "hot take", "unpopular opinion", "cringe", "cringe compilation",
        "roast battle", "tier list drama", "ex girlfriend", "ex boyfriend", "ex wife", "ex husband",
        "old crush", "high school crush", "stalk profile", "check ex", "check crush", "who unfollowed",
        "unfollowers", "follower count", "like count", "view count", "story viewers", "seen receipt",
        "read receipt", "ghosted", "check last seen", "online status", "typing indicator",
        // Passive video, memes & binging
        "funny clips", "meme page", "shitposts", "dank memes", "reels compilation", "tiktok compilation",
        "vines", "old vines", "bloopers", "outtakes", "fails", "epic fails", "instant karma",
        "public freakout", "road rage", "court cam", "true crime binge", "iceberg video",
        "video essay binge", "tierlist", "ranking video", "challenge video", "mrbeast", "prank war",
        "street interview", "podcast clips", "joe rogan clip", "streamer drama", "vtuber clip",
        "gacha pull", "pack opening", "crate opening", "box break", "loot box", "tier pull",
        "food porn", "street food binge", "cake decorating", "hydraulic press", "power washing",
        "carpet cleaning", "restoration video", "slime", "soap cutting", "asmr trigger",
        "animal clips", "puppy videos", "kitten videos", "raccoon videos", "capybara", "parrot",
        "goal highlights", "dunk highlights", "ko highlights", "match replay", "f1 highlights",
        "ufc highlights", "esports clips", "valorant clips", "clutch clips", "montage", "amv",
        "fancam", "kpop fancam", "edit audio", "sigma edit", "slowed reverb", "nostalgia edit",
        // Doom shopping & browsing
        "flash sale", "clearance", "deal hunting", "browse amazon", "browse myntra", "browse shein",
        "browse temu", "browse etsy", "wishlist browsing", "add to cart", "just browsing",
        "window shop", "check prices for fun", "sneaker drops", "thrift scroll", "outfit inspo",
        "makeup haul", "haul video", "unboxing haul", "amazon finds", "tiktok made me buy",
        // Avoidance, urges, sleep traps & autopilot
        "don't wanna study", "dont wanna study", "don't wanna work", "dont wanna work",
        "hate studying", "hate working", "so tired of work", "can't focus", "cant focus",
        "zero focus", "no focus", "brain fried", "brain fog", "mind blank", "staring at screen",
        "putting off", "later problem", "future me problem", "tomorrow me", "delaying",
        "avoiding chores", "avoiding email", "avoiding homework", "avoiding assignment",
        "need distraction", "need a distraction", "bored out of my mind", "dying of boredom",
        "nothing better", "literally nothing", "just killing time", "just passing time",
        "wasting my day", "no plan", "no goal", "no purpose", "random scroll", "aimless",
        "habit tap", "muscle memory tap", "clicked by mistake", "opened automatically",
        "just checking if anything new", "refreshing just in case", "maybe something posted",
        "fomo check", "quick lurk", "quick stalk", "tiny scroll", "mini scroll", "5 min scroll",
        "10 min scroll", "15 min scroll", "just 5 min reels", "just 10 min reels",
        "just 5 min shorts", "just 10 min shorts", "one episode", "one more episode",
        "next episode", "last episode", "one more game", "one more match", "one more round",
        "just one match", "rematch", "can't end on a loss", "cant end on a loss",
        "tilt queue", "rage queue", "scroll till sleepy", "watch till sleep", "fall asleep to",
        "cant fall asleep", "can't fall asleep", "tossing and turning", "doomscroll in bed",
        "lying in bed", "under the covers", "2 am", "3 am", "4 am", "5 am", "1 am", "past midnight",
        "after midnight", "midnight scroll", "late night scroll", "late night youtube", "late night reddit",
    )

    val EXTRA_HARD_REJECT_KEYWORDS = listOf(
        "watch reels", "some reels", "few reels", "couple reels", "quick reels", "more reels",
        "just 5 min reels", "just 10 min reels", "reels tab", "reels break", "reels compilation",
        "watch shorts", "some shorts", "few shorts", "couple shorts", "quick shorts", "more shorts",
        "just 5 min shorts", "just 10 min shorts", "shorts tab", "scroll tiktok", "watch tiktok",
        "doom scrolling", "infinite feed", "endless feed", "endless videos", "autoplay queue",
        "rage queue", "tilt queue", "can't end on a loss", "cant end on a loss", "stalk profile",
        "check ex", "check crush", "snark", "gossip page", "comment fight", "clapback",
        "scroll till sleepy", "watch till sleep", "doomscroll in bed", "lying in bed",
        "past midnight", "after midnight", "midnight scroll", "late night scroll",
        "late night youtube", "late night reddit", "bored out of my mind", "dying of boredom",
        "nothing better", "just killing time", "just passing time", "wasting my day",
        "no goal", "no purpose", "random scroll", "aimless", "future me problem",
        "avoiding chores", "avoiding homework", "avoiding assignment", "avoiding email",
        "tiktok made me buy", "window shop", "just browsing", "fomo check", "quick lurk",
        "quick stalk", "tiny scroll", "mini scroll", "5 min scroll", "10 min scroll",
    )

    val EXTRA_NEGOTIATE_KEYWORDS = listOf(
        "double it", "triple it", "round up", "bump it up", "five more minutes", "ten more minutes",
        "fifteen more", "twenty more", "add 5", "add 10", "add 15", "add 20", "give me 10",
        "give me 15", "give me 20", "give me 30", "need 10 more", "need 15 more", "need 20 more",
        "can you extend", "stretch it", "push it to", "raise it to", "change it to",
        "make that", "turn it into", "instead of", "too little", "barely enough", "way too short",
        "not nearly enough", "come on man", "come on friend", "be cool", "be lenient",
        "just for today", "special exception", "exception", "one exception", "pretty plz",
        "begging", "i beg", "seriously please", "honestly promise", "swear i'll stop",
        "i'll close it right after", "ill close it right after", "i'll stop on time",
        "timer won't even notice", "relax the limit", "unlock for a bit", "open it briefly",
        "grant me", "spot me", "hook it up", "throw me a bone", "give me a pass",
    )

    val EXTRA_APP_CATEGORIES: Map<String, AppCategory> = mapOf(
        // Video & Audio
        "youtube music" to AppCategory.VIDEO,
        "yt music" to AppCategory.VIDEO,
        "apple music" to AppCategory.VIDEO,
        "pandora" to AppCategory.VIDEO,
        "tidal" to AppCategory.VIDEO,
        "deezer" to AppCategory.VIDEO,
        "audible" to AppCategory.VIDEO,
        "pocket casts" to AppCategory.VIDEO,
        "rumble" to AppCategory.VIDEO,
        "dailymotion" to AppCategory.VIDEO,
        "nebula" to AppCategory.VIDEO,
        "dropout" to AppCategory.VIDEO,
        "mubi" to AppCategory.VIDEO,
        "tubi" to AppCategory.VIDEO,
        "pluto tv" to AppCategory.VIDEO,
        "paramount" to AppCategory.VIDEO,
        "espn" to AppCategory.VIDEO,
        "f1 tv" to AppCategory.VIDEO,
        "dazn" to AppCategory.VIDEO,
        "zee5" to AppCategory.VIDEO,
        "jiohotstar" to AppCategory.VIDEO,
        // Social
        "ig" to AppCategory.SOCIAL,
        "insta" to AppCategory.SOCIAL,
        "snap" to AppCategory.SOCIAL,
        "fb" to AppCategory.SOCIAL,
        "lemon8" to AppCategory.SOCIAL,
        "clubhouse" to AppCategory.SOCIAL,
        "nextdoor" to AppCategory.SOCIAL,
        "wechat moments" to AppCategory.SOCIAL,
        "xiaohongshu" to AppCategory.SOCIAL,
        "rednote" to AppCategory.SOCIAL,
        "weibo" to AppCategory.SOCIAL,
        "vk" to AppCategory.SOCIAL,
        "strava" to AppCategory.SOCIAL,
        "letterboxd" to AppCategory.SOCIAL,
        "goodreads" to AppCategory.SOCIAL,
        "9gag" to AppCategory.SOCIAL,
        "ifunny" to AppCategory.SOCIAL,
        "imgur" to AppCategory.SOCIAL,
        // Messaging
        "sms" to AppCategory.MESSAGING,
        "text" to AppCategory.MESSAGING,
        "groupme" to AppCategory.MESSAGING,
        "element" to AppCategory.MESSAGING,
        "zulip" to AppCategory.MESSAGING,
        "mattermost" to AppCategory.MESSAGING,
        "zoom" to AppCategory.MESSAGING,
        "google meet" to AppCategory.MESSAGING,
        "skype" to AppCategory.MESSAGING,
        "facetime" to AppCategory.MESSAGING,
        "kakaotalk" to AppCategory.MESSAGING,
        "zalo" to AppCategory.MESSAGING,
        "hike" to AppCategory.MESSAGING,
        "threema" to AppCategory.MESSAGING,
        // Productivity
        "todoist" to AppCategory.PRODUCTIVITY,
        "ticktick" to AppCategory.PRODUCTIVITY,
        "trello" to AppCategory.PRODUCTIVITY,
        "asana" to AppCategory.PRODUCTIVITY,
        "clickup" to AppCategory.PRODUCTIVITY,
        "monday" to AppCategory.PRODUCTIVITY,
        "linear" to AppCategory.PRODUCTIVITY,
        "jira" to AppCategory.PRODUCTIVITY,
        "evernote" to AppCategory.PRODUCTIVITY,
        "onenote" to AppCategory.PRODUCTIVITY,
        "logseq" to AppCategory.PRODUCTIVITY,
        "anki" to AppCategory.PRODUCTIVITY,
        "quizlet" to AppCategory.PRODUCTIVITY,
        "canvas" to AppCategory.PRODUCTIVITY,
        "classroom" to AppCategory.PRODUCTIVITY,
        "google classroom" to AppCategory.PRODUCTIVITY,
        "blackboard" to AppCategory.PRODUCTIVITY,
        "duolingo" to AppCategory.PRODUCTIVITY,
        "coursera" to AppCategory.PRODUCTIVITY,
        "udemy" to AppCategory.PRODUCTIVITY,
        "khan academy" to AppCategory.PRODUCTIVITY,
        "perplexity" to AppCategory.PRODUCTIVITY,
        "copilot" to AppCategory.PRODUCTIVITY,
        "duckduckgo" to AppCategory.PRODUCTIVITY,
        "vivaldi" to AppCategory.PRODUCTIVITY,
        "samsung internet" to AppCategory.PRODUCTIVITY,
        // Shopping
        "zepto" to AppCategory.SHOPPING,
        "instacart" to AppCategory.SHOPPING,
        "doordash" to AppCategory.SHOPPING,
        "ubereats" to AppCategory.SHOPPING,
        "grubhub" to AppCategory.SHOPPING,
        "deliveroo" to AppCategory.SHOPPING,
        "bigbasket" to AppCategory.SHOPPING,
        "nykaa fashion" to AppCategory.SHOPPING,
        "tata cliq" to AppCategory.SHOPPING,
        "zalando" to AppCategory.SHOPPING,
        "asos" to AppCategory.SHOPPING,
        "zara" to AppCategory.SHOPPING,
        "h&m" to AppCategory.SHOPPING,
        "uniqlo" to AppCategory.SHOPPING,
        "nike" to AppCategory.SHOPPING,
        "depop" to AppCategory.SHOPPING,
        "poshmark" to AppCategory.SHOPPING,
        "mercari" to AppCategory.SHOPPING,
        "stockx" to AppCategory.SHOPPING,
        "sephora" to AppCategory.SHOPPING,
        "best buy" to AppCategory.SHOPPING,
        "ikea" to AppCategory.SHOPPING,
        "shopify" to AppCategory.SHOPPING,
        // Games
        "pokemon go" to AppCategory.GAMES,
        "clash royale" to AppCategory.GAMES,
        "clash of clans" to AppCategory.GAMES,
        "brawl stars" to AppCategory.GAMES,
        "royal match" to AppCategory.GAMES,
        "monopoly go" to AppCategory.GAMES,
        "stumble guys" to AppCategory.GAMES,
        "wild rift" to AppCategory.GAMES,
        "league of legends" to AppCategory.GAMES,
        "mobile legends" to AppCategory.GAMES,
        "dota" to AppCategory.GAMES,
        "marvel snap" to AppCategory.GAMES,
        "hearthstone" to AppCategory.GAMES,
        "balatro" to AppCategory.GAMES,
        "slay the spire" to AppCategory.GAMES,
        "stardew" to AppCategory.GAMES,
        "terraria" to AppCategory.GAMES,
        "geometry dash" to AppCategory.GAMES,
        "8 ball pool" to AppCategory.GAMES,
        "ludo" to AppCategory.GAMES,
        "efootball" to AppCategory.GAMES,
        "fc mobile" to AppCategory.GAMES,
        "ea sports" to AppCategory.GAMES,
        "wordle" to AppCategory.GAMES,
        "sudoku" to AppCategory.GAMES,
        "crossword" to AppCategory.GAMES,
        "duels" to AppCategory.GAMES,
        "xbox" to AppCategory.GAMES,
        "playstation" to AppCategory.GAMES,
        "discord activities" to AppCategory.GAMES,
        // News & Reading
        "apple news" to AppCategory.NEWS,
        "google news" to AppCategory.NEWS,
        "bloomberg" to AppCategory.NEWS,
        "wsj" to AppCategory.NEWS,
        "ft" to AppCategory.NEWS,
        "economist" to AppCategory.NEWS,
        "washington post" to AppCategory.NEWS,
        "guardian" to AppCategory.NEWS,
        "the hindu" to AppCategory.NEWS,
        "times of india" to AppCategory.NEWS,
        "indian express" to AppCategory.NEWS,
        "mint" to AppCategory.NEWS,
        "techcrunch" to AppCategory.NEWS,
        "the verge" to AppCategory.NEWS,
        "hacker news" to AppCategory.NEWS,
        "wired" to AppCategory.NEWS,
        "arstechnica" to AppCategory.NEWS,
        "atlantic" to AppCategory.NEWS,
        "new yorker" to AppCategory.NEWS,
        "kobo" to AppCategory.NEWS,
        "libby" to AppCategory.NEWS,
        "scribd" to AppCategory.NEWS,
        "instapaper" to AppCategory.NEWS,
        "readwise" to AppCategory.NEWS,
    )

    val SITUATION_KEYWORDS: List<Pair<SituationTag, List<String>>> = listOf(
        SituationTag.MEDICAL_SAFETY to listOf(
            "hospital", "er", "doctor", "medical", "medicine", "pharmacy", "ambulance", "police",
            "fire", "injury", "injured", "fever", "bleeding", "pain", "allergy", "asthma", "inhaler",
            "epipen", "fainted", "migraine", "panic attack", "crisis", "helpline", "911", "112",
            "108", "999", "first aid", "prescription", "vet", "anaphylaxis", "seizure", "urgent care",
            "poison", "burn", "fracture", "blood pressure", "blood sugar", "insulin",
        ),
        SituationTag.AUTH_BANKING to listOf(
            "otp", "2fa", "two factor", "totp", "verification", "verify", "bank", "upi", "gpay",
            "phonepe", "paytm", "transfer", "wire", "fraud", "stolen card", "block card", "freeze card",
            "password reset", "login code", "authenticator", "locked out", "kyc", "chargeback",
            "payroll", "rent due", "tax deadline", "overdue", "security alert", "magic link", "mfa",
        ),
        SituationTag.TRAVEL_TRANSIT to listOf(
            "flight", "boarding", "airport", "gate change", "flight delay", "train", "metro",
            "bus ticket", "uber", "lyft", "ola", "rapido", "cab", "taxi", "directions", "navigate",
            "lost", "stuck", "stranded", "pickup", "drop off", "breakdown", "flat tire", "tow truck",
            "missed train", "missed flight", "passport", "visa", "embassy", "terminal", "customs",
            "running late", "road closed", "detour",
        ),
        SituationTag.FAMILY to listOf(
            "mom", "dad", "mother", "father", "parents", "grandma", "grandpa", "sister", "brother",
            "sibling", "family", "kid", "kids", "child", "baby", "toddler", "daycare", "school nurse",
            "spouse", "wife", "husband", "relative", "funeral", "elder care", "school pickup",
        ),
        SituationTag.WORK_CRISIS to listOf(
            "prod down", "production down", "outage", "incident", "sev1", "sev0", "pagerduty",
            "on call", "oncall", "server down", "hotfix", "rollback", "client emergency",
            "database down", "data loss", "ddos", "war room", "sla breach", "security incident",
            "deadline", "due now", "due tonight", "final upload", "submission closing",
        ),
        SituationTag.HOME_EMERGENCY to listOf(
            "water leak", "gas leak", "gas smell", "burst pipe", "flooding", "power outage",
            "blackout", "short circuit", "smoke", "smoke alarm", "burglar", "break in", "locksmith",
            "plumber", "electrician", "evacuation", "earthquake", "storm warning", "wildfire",
            "hurricane", "tornado", "missing pet", "dog escaped", "cat missing", "locked keys",
        ),
        SituationTag.BEDTIME_SLEEP to listOf(
            "sleep", "insomnia", "midnight", "late night", "bedtime", "in bed", "before bed",
            "before sleep", "can't sleep", "cant sleep", "cannot sleep", "wide awake",
            "still awake", "1am", "2am", "3am", "4am", "5am", "1 am", "2 am", "3 am", "4 am",
            "revenge bedtime", "tossing and turning", "under the covers", "scroll till sleepy",
            "watch till sleep",
        ),
        SituationTag.REELS_SHORTS to listOf(
            "reel", "reels", "short", "shorts", "tiktok", "tik tok", "fyp", "for you page",
            "explore page", "infinite scroll", "endless scroll", "mindless scroll", "doomscroll",
            "doom scroll", "autoplay", "swipe", "brainrot", "brain rot", "spotlight",
        ),
        SituationTag.STALKING_DRAMA to listOf(
            "stalk", "stalking", "lurk", "lurking", "my ex", "ex's", "crush", "gossip", "drama",
            "snark", "rage bait", "ragebait", "twitter fight", "comment fight", "clapback",
            "beef", "ratio", "troll", "cancel culture", "tea spill", "unfollowers", "who viewed",
            "last seen", "story viewers", "rumors",
        ),
        SituationTag.IMPULSE_SHOPPING to listOf(
            "window shopping", "window shop", "doom shopping", "impulse buy", "browse clothes",
            "browse deals", "flash sale", "clearance", "deal hunting", "add to cart",
            "just browsing", "sneaker drops", "thrift scroll", "haul", "tiktok made me buy",
            "browse amazon", "browse myntra", "browse shein", "browse temu", "browse etsy",
        ),
        SituationTag.GAMING_MATCH to listOf(
            "one more game", "one more match", "one more round", "just one match", "rematch",
            "rage queue", "tilt queue", "cant end on a loss", "can't end on a loss", "gacha pull",
            "loot box", "pack opening", "ranked", "matchmaking", "gameplay", "twitch", "livestream",
        ),
        SituationTag.NEWS_DOOMSCROLL to listOf(
            "breaking news", "headline", "live blog", "refresh feed", "politics thread",
            "twitter news", "election", "crash news", "doomscroll news", "market crash",
        ),
        SituationTag.PROCRASTINATION to listOf(
            "procrastinat", "avoiding", "avoid work", "avoid studying", "don't want to work",
            "dont want to study", "don't wanna study", "dont wanna work", "hate studying",
            "zero motivation", "unmotivated", "lazy", "putting off", "future me problem",
            "can't focus", "cant focus", "brain fried", "need distraction", "need a distraction",
        ),
        SituationTag.EXAM_STUDY to listOf(
            "exam", "midterm", "final", "quiz", "revision", "revise", "syllabus", "homework",
            "assignment", "flashcard", "anki", "past paper", "problem set", "calculus", "algebra",
            "physics", "chemistry", "biology", "sat", "act", "gre", "gmat", "jee", "neet", "upsc",
            "ielts", "toefl", "mcat", "lsat", "lecture", "textbook", "viva", "dissertation", "thesis",
        ),
        SituationTag.WORK_CODE to listOf(
            "coding", "code", "debug", "debugging", "python", "kotlin", "java", "javascript",
            "typescript", "react", "android", "ios", "sql", "database", "github", "gitlab",
            "pull request", "code review", "refactor", "algorithm", "leetcode", "docker", "kubernetes",
            "aws", "gcp", "azure", "api", "docs", "documentation", "sprint", "jira", "linear",
            "excel", "sheets", "spreadsheet", "client", "presentation", "slides", "deck", "proposal",
        ),
        SituationTag.CREATIVE_WORK to listOf(
            "figma", "sketch", "design", "wireframe", "prototype", "canva", "photoshop",
            "illustrator", "lightroom", "premiere", "davinci", "blender", "video edit",
            "color grading", "ableton", "fl studio", "logic pro", "music production", "screenplay",
            "typography", "branding", "sketching", "watercolor", "oil painting", "upload", "publish",
        ),
        SituationTag.SOCIAL_REPLY to listOf(
            "reply", "respond", "dm", "dms", "text", "message", "inbox", "unread", "email",
            "mail", "gmail", "outlook", "group chat", "coworker", "colleague", "roommate",
            "landlord", "birthday wish", "congratulate", "apologize", "rsvp", "invite", "coordinate",
        ),
        SituationTag.HEALTH_FITNESS to listOf(
            "workout", "gym", "exercise", "stretch", "yoga", "pilates", "meditation", "breathwork",
            "running", "cycling", "swimming", "warmup", "cooldown", "macros", "calories",
            "protein", "form check", "mobility", "rehab", "physical therapy", "hiit",
        ),
        SituationTag.MEAL_BREAK to listOf(
            "dinner", "lunch", "breakfast", "brunch", "supper", "coffee", "chai", "tea break",
            "lunch break", "dinner break", "snack", "eat", "eating", "matcha", "espresso", "boba",
        ),
        SituationTag.COMMUTE to listOf(
            "commute", "commuting", "on the bus", "on the train", "on the metro", "subway",
            "in the cab", "uber ride", "waiting room", "waiting in line", "queue", "layover",
            "airport lounge", "bus stop", "ferry", "road trip", "passenger seat",
        ),
        SituationTag.EARNED_BREAK to listOf(
            "after work", "after study", "after studying", "after class", "after exam",
            "done studying", "finished studying", "finished work", "done with work", "wrapped up",
            "earned it", "earned a break", "pomodoro break", "study break", "work break",
            "clocked out", "hit my goal", "submitted assignment", "merged my pr",
        ),
        SituationTag.LOGISTICS_ERRAND to listOf(
            "recipe", "cooking", "grocery", "groceries", "order", "delivery", "tracking", "refund",
            "receipt", "return", "warranty", "support", "customer service", "address", "map",
            "booking", "reservation", "appointment", "reschedule", "wifi", "router", "bill", "budget",
        ),
    )

    fun detectSituation(lower: String): SituationTag {
        for ((tag, keywords) in SITUATION_KEYWORDS) {
            if (keywords.any { lower.contains(it) }) return tag
        }
        return SituationTag.GENERAL
    }

    /**
     * Rich situation-specific reply bank (pass, hold, or wait) so different contexts produce distinct,
     * genuinely tailored responses across every app and personality.
     */
    fun situationUrgentReplies(
        tag: SituationTag,
        appName: String,
        span: String,
        personality: GatekeeperPersonality,
    ): List<String> = when (tag) {
        SituationTag.MEDICAL_SAFETY -> listOf(
            "Health comes before every rule. $span unlocked for $appName — take care.",
            "No friction when someone needs care. Here's $span on $appName.",
            "Go right ahead — $span is open. Hope everything is okay.",
            "Medical things always bypass the gate. $span unlocked.",
            "Take care of yourself or them first. $span on $appName, right now.",
            "Screen limits pause for health. $span is yours.",
            "Open immediately. $span unlocked for $appName.",
            "Handle the health stuff without rushing. $span granted.",
        )
        SituationTag.AUTH_BANKING -> listOf(
            "Security codes and banking don't wait. $span unlocked on $appName.",
            "Grab the code, sort the payment, close it cleanly. $span.",
            "Auth & money tasks skip the line. $span on $appName.",
            "Go verify and lock it down — $span is open.",
            "Quick banking pass granted: $span. Double-check the alert and hop out.",
            "Of course — handle the security check. $span unlocked.",
            "Zero friction for 2FA and urgent payments. $span.",
            "All yours for $span. Stay safe with that alert.",
        )
        SituationTag.TRAVEL_TRANSIT -> listOf(
            "Don't miss your ride or gate. $span unlocked for $appName.",
            "Travel chaos gets an instant green light. $span.",
            "Go catch it — $span is open on $appName. Safe travels!",
            "Check your gate, route, or driver right away. $span granted.",
            "Transit comes first. $span unlocked — get there smoothly.",
            "Instant travel pass: $span on $appName.",
            "Open and check your booking. $span on the clock.",
            "Boarding and pickups never wait at this gate. $span.",
        )
        SituationTag.FAMILY -> listOf(
            "Family comes first, always. $span unlocked for $appName.",
            "Go check in with them — $span is open.",
            "Never making you wait on family. Here's $span on $appName.",
            "Take $span and give them your full attention.",
            "Real people over screen rules. $span unlocked.",
            "Go answer them — $span on the clock.",
            "Family call or message gets a fast pass: $span.",
            "Always an immediate yes for family. $span.",
        )
        SituationTag.WORK_CRISIS -> listOf(
            "Production fires beat screen limits. $span unlocked on $appName.",
            "Go put out the fire — $span granted. Good luck!",
            "Incident response cleared instantly: $span.",
            "Handle the deadline first, reset later. $span on $appName.",
            "War-room pass active: $span. Get it sorted cleanly.",
            "Critical work gets priority access. $span unlocked.",
            "Go ship the fix — $span on the clock.",
            "Zero hesitation for a live incident. $span on $appName.",
        )
        SituationTag.HOME_EMERGENCY -> listOf(
            "Take care of your home first. $span unlocked immediately.",
            "Safety and home emergencies skip the queue. $span on $appName.",
            "Go handle it right now — $span is open.",
            "Hope everything stays safe. $span unlocked.",
            "No timer friction when something urgent happens at home. $span.",
            "Fast pass granted for $span. Deal with it safely.",
        )
        else -> when (personality) {
            GatekeeperPersonality.GENTLE -> listOf(
                "Go take care of that — $span unlocked for $appName.",
                "Important things come first. Here's $span.",
                "All clear. Take $span and handle what matters.",
                "No hesitation here. $span is open on $appName.",
            )
            GatekeeperPersonality.BLUNT -> listOf(
                "Urgent. $span. Go.",
                "Handle it now. $span on $appName.",
                "Approved immediately. $span.",
                "Priority pass: $span.",
            )
            GatekeeperPersonality.PLAYFUL -> listOf(
                "Express lane unlocked! $span for $appName.",
                "Boom — green light for $span. Go handle it!",
                "VIP urgent pass: $span on the clock!",
                "Gate's wide open! $span, go crush it.",
            )
            GatekeeperPersonality.WITTY -> listOf(
                "Even strict gatekeepers yield to real life. $span.",
                "Consider the red carpet rolled out. $span.",
                "Actual urgency detected — instant override. $span.",
                "Drawbridge lowered. Take $span on $appName.",
            )
        }
    }

    fun situationStudyReplies(
        tag: SituationTag,
        appName: String,
        span: String,
        trimmed: Boolean,
        personality: GatekeeperPersonality,
    ): List<String> = when {
        tag == SituationTag.EXAM_STUDY && !trimmed -> listOf(
            "Exam prep earns a clean lane. $span on $appName — stay locked in.",
            "Go crush that revision. $span unlocked, skip the distractions.",
            "Solid study goal. $span on $appName — keep notes open beside you.",
            "Future you is going to love this study block. $span granted.",
            "Quiz and exam prep cleared: $span. Close it the second you wrap the chapter.",
            "Study session unlocked for $span. Mute everything unrelated.",
            "Active recall beats scrolling every time. $span on $appName.",
            "Locked in for $span — go nail that topic.",
        )
        tag == SituationTag.WORK_CODE && !trimmed -> listOf(
            "Builder mode cleared. $span on $appName — ship the thing, skip the tabs.",
            "Docs, code, and work tools get the green light. $span unlocked.",
            "Go solve the bug and get out before the sidebar steals you. $span.",
            "Deep work pass: $span on $appName. One tab, one goal.",
            "Cleared for technical work — $span on the clock.",
            "Debug mode enabled for $span. Try not to drift into unrelated threads.",
            "Clean engineering mission. $span unlocked on $appName.",
            "Focus on the task in front of you — $span is yours.",
        )
        tag == SituationTag.CREATIVE_WORK && !trimmed -> listOf(
            "Making something beats consuming something. $span unlocked on $appName.",
            "Creative mode approved! $span — build, export, and close.",
            "Go create your piece — $span on $appName.",
            "Craft pass granted: $span. Keep the feed closed while you create.",
            "Turning ideas into output — love it. $span unlocked.",
            "Studio window open for $span on $appName.",
        )
        tag == SituationTag.EXAM_STUDY && trimmed -> listOf(
            "Let's run a sharp $span study sprint first — check back after your chapter.",
            "Starting with a focused $span block keeps recall strong. Ready to roll?",
            "I'll open $span now so the revision stays crisp, not scattered.",
            "Checkpoint at $span — finish one section, then re-up if needed.",
        )
        tag == SituationTag.WORK_CODE && trimmed -> listOf(
            "Let's kick off with a $span build sprint — come back when that ticket moves.",
            "Starting with $span keeps the debugging loop tight. Go ship it.",
            "Capping round one at $span so research stays laser-focused.",
            "Time-boxed to $span. Check back if you still need round two.",
        )
        else -> when (personality) {
            GatekeeperPersonality.GENTLE -> listOf(
                "Go make steady progress. $span on $appName.",
                "Intentional focus feels good — $span unlocked.",
            )
            GatekeeperPersonality.BLUNT -> listOf(
                "Productive goal. $span. No detours.",
                "Approved for $span. Stay on task.",
            )
            GatekeeperPersonality.PLAYFUL -> listOf(
                "Brain-gains unlocked! $span on $appName.",
                "Lock in for $span — side quests banned!",
            )
            GatekeeperPersonality.WITTY -> listOf(
                "Using $appName responsibly — bold move. $span.",
                "Scholarly pass stamped: $span. Dodge autoplay.",
            )
        }
    }

    fun situationPracticalReplies(
        tag: SituationTag,
        category: AppCategory,
        appName: String,
        span: String,
    ): List<String> = when (tag) {
        SituationTag.SOCIAL_REPLY -> listOf(
            "Reply to the message and slip back out. $span on $appName.",
            "Quick conversation pass: $span. Skip the main feed on your way in.",
            "Clear that inbox message in $span and close it cleanly.",
            "Real connection over passive scrolling — $span unlocked.",
            "Jump straight to the thread, send the reply, bounce. $span.",
            "Direct message pass: $span on $appName.",
        )
        SituationTag.HEALTH_FITNESS -> listOf(
            "Look up your form or routine and get moving. $span unlocked.",
            "Fitness beats feeds — $span on $appName. Have a great session!",
            "Grab the stretch or workout video in $span and press play.",
            "Workout pass active: $span. Put the phone down once the set starts.",
            "Take care of your body — $span unlocked on $appName.",
        )
        SituationTag.LOGISTICS_ERRAND -> listOf(
            "Handle the errand, close the tab, reclaim your hour. $span.",
            "Quick admin pass: $span on $appName. Get it sorted cleanly.",
            "Order, track, or look up the info — $span is plenty.",
            "Errand cleared for $span. Don't stay to window-shop.",
            "Go grab the recipe, route, or confirmation — $span unlocked.",
        )
        else -> when (category) {
            AppCategory.MESSAGING -> listOf(
                "Reply cleanly and close the chat loop. $span on $appName.",
                "Handle the message in $span and leave group-chat noise for later.",
            )
            AppCategory.SHOPPING -> listOf(
                "Buy what's on your list, skip the deals carousel. $span.",
                "Checkout mission only — $span on $appName.",
            )
            AppCategory.NEWS -> listOf(
                "Quick headline check: $span. Don't get pulled into live refresh loops.",
                "Check the one update you need and hop out. $span.",
            )
            AppCategory.VIDEO -> listOf(
                "Search the one video you came for, ignore the sidebar. $span.",
                "Targeted watch pass: $span on $appName.",
            )
            AppCategory.SOCIAL -> listOf(
                "Do the one check you came for — don't open Explore. $span.",
                "Quick in-and-out on $appName: $span.",
            )
            else -> listOf(
                "Clear practical task. $span on $appName.",
                "Quick errand unlocked: $span.",
            )
        }
    }

    fun situationBreakReplies(tag: SituationTag, appName: String, span: String): List<String> = when (tag) {
        SituationTag.MEAL_BREAK -> listOf(
            "Enjoy your meal! Here's $span on $appName — taste the food, not the algorithm.",
            "Lunch/coffee break unlocked: $span. Stop gently when your timer wraps.",
            "Refuel mode: $span on $appName. Enjoy the pause.",
            "Good company for a snack or coffee — $span unlocked.",
        )
        SituationTag.COMMUTE -> listOf(
            "Commute wait pass: $span on $appName. Close it before you hit your stop.",
            "Passing a transit wait cleanly — $span unlocked.",
            "Queue duty gets $span on $appName. Easy and bounded.",
            "Timed ride pass: $span. Enjoy the stretch between stops.",
        )
        SituationTag.EARNED_BREAK -> listOf(
            "You earned a real reset after finishing your task. $span on $appName.",
            "Clean finish deserves a clean break. $span unlocked.",
            "Wrapping up work properly is rare — enjoy $span guilt-free.",
            "Earned pause granted: $span. Recharge and come back sharp.",
        )
        else -> emptyList()
    }

    fun situationHoldReplies(
        tag: SituationTag,
        category: AppCategory,
        appName: String,
        clock: String,
        dailyLimitLabel: String?,
        personality: GatekeeperPersonality,
    ): List<String> = when (tag) {
        SituationTag.BEDTIME_SLEEP -> listOf(
            "It\u2019s $clock, and you wanted an earlier bedtime.",
            "It\u2019s $clock \u2014 scrolling won\u2019t help you fall asleep. Not right now.",
            "Save $appName for tomorrow morning. It\u2019s already $clock.",
            "Past bedtime at $clock. Your brain needs quiet, not a feed.",
            "It\u2019s $clock \u2014 tomorrow you will thank yourself for sleeping instead.",
            "Late night holds are non-negotiable. $appName stays off until morning.",
            "Nothing on $appName at $clock is worth wrecking tomorrow\u2019s energy.",
            "Screen off time \u2014 it\u2019s $clock. Save it for tomorrow.",
            "Holding off for bedtime. Rest beats scrolling every single night.",
            "Blue light at $clock is a rough trade for rest. Holding on $appName.",
            "Sleep debt collects interest fast. Save $appName for daylight.",
            "Close your eyes instead of refreshing $appName at $clock.",
        )
        SituationTag.STALKING_DRAMA -> listOf(
            "Nothing good lives in comment fights or exes\u2019 profiles. Holding on $appName.",
            "Drama feeds borrow your peace and leave nothing behind. Not right now.",
            "Skip the curiosity spiral \u2014 $appName stays closed for now.",
            "Protecting your calm from outrage bait today. Hard pass.",
            "Checking who viewed or posted won\u2019t bring peace. Holding off.",
            "Not sponsoring a gossip detour on $appName right now.",
            "Saving your afternoon from a drama rabbit hole. Gate stays shut.",
            "Curiosity about drama rarely ends well. Sit this one out.",
        )
        SituationTag.IMPULSE_SHOPPING -> listOf(
            "Wait 24 hours before impulse browsing. $appName stays closed for now.",
            "Window shopping turns into mystery packages fast. Holding on $appName.",
            "Your wallet just thanked me for blocking this. Not right now.",
            "If you still need it tomorrow, buy it with a clear head. Holding.",
            "Skipping the flash-sale dopamine trap on $appName.",
            "No doom-shopping pass right now. Put it on a list for later.",
            "Flash sales are designed to rush you. Save $appName for a planned buy.",
        )
        SituationTag.GAMING_MATCH -> listOf(
            "One more match rarely stops at one. Holding on $appName for now.",
            "Queueing on tilt never feels as good as stepping back. Gate stays shut.",
            "Gacha pulls and rematch loops can wait. Save $appName for earned downtime.",
            "Ending on your own terms beats chasing one more win. Not right now.",
            "Holding off on another round \u2014 take a short walk and reset first.",
            "The match queue will still be there after you finish what matters.",
        )
        SituationTag.PROCRASTINATION -> listOf(
            "Opening $appName won\u2019t make the task smaller. Holding so you can start one tiny step.",
            "I hear the low motivation \u2014 let\u2019s still skip the distraction spiral.",
            "Do five minutes of the real task first, then we can talk. Holding on $appName.",
            "Avoidance feels sweet for ten seconds and stressful for two hours. Not right now.",
            "Protecting future you from a procrastination loop. $appName stays closed.",
            "Take a 2-minute stretch instead of hiding inside $appName.",
            "Tough tasks feel lighter the moment you begin. Gate stays shut for now.",
        )
        SituationTag.NEWS_DOOMSCROLL -> listOf(
            "Refreshing breaking headlines won\u2019t change them. Holding on $appName.",
            "News loops feed stress faster than clarity. Check a calm summary later.",
            "Not right now \u2014 give your nervous system a break from headlines.",
            "The world will still update without you refreshing every two minutes. Holding.",
            "Hard pass on doomscrolling headlines right now.",
        )
        SituationTag.REELS_SHORTS -> when (personality) {
            GatekeeperPersonality.GENTLE -> listOf(
                "Sounds like a scroll spiral. Let\u2019s skip $appName for now.",
                "Reels always turn into more than ten minutes. Holding on this one.",
                "Short feeds pull focus fast. Let\u2019s hold off on $appName for a bit.",
                "Not right now \u2014 let\u2019s save your attention for something you\u2019ll enjoy more.",
                "Let\u2019s skip the endless feed right now. Your mind will feel clearer.",
                "Holding gently \u2014 reels are designed to keep you longer than you planned.",
                "Let\u2019s sit this one out and skip $appName for now.",
                "Short clips feel tiny, then suddenly an hour vanishes. Holding off.",
            )
            GatekeeperPersonality.BLUNT -> listOf(
                "That\u2019s a scroll trap. Holding on $appName.",
                "No reels pass right now. Not worth it.",
                "Hard pass on endless scrolling. $appName stays closed for now.",
                "Skip the feed. Not right now.",
                "Holding. Short-form clips eat your whole hour.",
                "Firm no on reels. Go do something real.",
                "Gate stays shut for mindless scrolling.",
                "Algorithm loses this round. Staying closed.",
            )
            GatekeeperPersonality.PLAYFUL -> listOf(
                "Caught the scroll monster early! Let\u2019s skip $appName.",
                "Ten minutes of reels? We both know that\u2019s a trap. Holding.",
                "No dice! Not feeding the scroll monster today.",
                "Dodged a 45-minute black hole! $appName stays closed for now.",
                "Swipe denied \u2014 save it for later and protect your vibe!",
                "Nice try, algorithm! Holding off on $appName.",
                "Scroll trap spotted from a mile away. Gate stays shut!",
                "Saved you from 80 clips you won\u2019t remember tonight!",
            )
            GatekeeperPersonality.WITTY -> listOf(
                "Points for honesty. Still a no for endless scrolling.",
                "Your future self just thanked me for holding on $appName.",
                "A 30-second clip rarely ends at 30 seconds. Hard pass.",
                "Protecting you from the infinite swipe casino. Not right now.",
                "Reels promise a break and steal an hour. Holding off.",
                "Consider your attention span officially defended. Blocking this.",
                "Zero nutritional value in that feed. Save it for never, or at least tomorrow.",
                "That autoplay lever stays pulled off right now.",
            )
        }
        else -> {
            val base = when (category) {
                AppCategory.SOCIAL -> listOf(
                    "The feed will recycle the same posts later. Holding on $appName.",
                    "Autopilot social check blocked. Give your mind a quiet minute instead.",
                    "No scroll pass right now \u2014 text the person directly if you miss them.",
                )
                AppCategory.VIDEO -> listOf(
                    "Skipping aimless watching on $appName for now.",
                    "Pick one video later with intent \u2014 holding off on browsing right now.",
                    "Autoplay trap avoided. $appName stays closed for now.",
                )
                AppCategory.GAMES -> listOf(
                    "Holding off on a quick session \u2014 save $appName for when your day wraps up.",
                    "Not right now. Protect your focus block before queuing up.",
                )
                AppCategory.SHOPPING -> listOf(
                    "Save the cart for tomorrow. Holding on $appName.",
                    "Skipping aimless browsing today \u2014 your wallet thanks you.",
                )
                else -> emptyList()
            }
            val limitLine = if (dailyLimitLabel != null) {
                listOf(
                    "Already hit your $dailyLimitLabel limit on $appName. Not right now.",
                    "You\u2019re past your $dailyLimitLabel timer today \u2014 holding the line.",
                )
            } else {
                emptyList()
            }
            base + limitLine
        }
    }

    val EXTRA_ALT_SUGGESTIONS: Map<AppCategory, List<String>> = mapOf(
        AppCategory.VIDEO to listOf(
            "Watch one chosen video on a bigger screen later, not in the swipe feed.",
            "Put your phone in another room for 10 minutes and reset.",
            "Try listening to music or a podcast instead of staring at clips.",
            "Turn off autoplay next time you open the app.",
        ),
        AppCategory.SOCIAL to listOf(
            "Call or voice-note one real friend instead of checking the feed.",
            "Write down what you want to say — send it during your break.",
            "Step outside for fresh air and leave the phone on your desk.",
            "Do 10 slow breaths and watch the urge drop.",
        ),
        AppCategory.MESSAGING to listOf(
            "Set a 2-minute timer when you check messages next.",
            "Pin only family or urgent chats so scrolling feels boring.",
            "Reply in batches instead of reacting to every ping.",
        ),
        AppCategory.GAMES to listOf(
            "Drink a full glass of water and stretch your wrists and back.",
            "Play one match only as a reward after finishing your next block.",
            "Swap screen tension for a quick 5-minute walk.",
        ),
        AppCategory.SHOPPING to listOf(
            "Screenshot the item into a 'Think about it' note and wait 48 hours.",
            "Unsubscribe from one promo notification instead of browsing.",
            "Check if you actually need it or if you're just tired right now.",
        ),
        AppCategory.NEWS to listOf(
            "Read one thoughtful newsletter once a day instead of live feeds.",
            "Mute breaking-news alerts until tomorrow morning.",
            "Take five quiet minutes — urgency in headlines rarely matches real life.",
        ),
        AppCategory.PRODUCTIVITY to listOf(
            "Write your single target task on a sticky note before opening.",
            "Close unrelated tabs before starting the timer.",
            "Start with the smallest 2-minute step.",
        ),
        AppCategory.GENERAL to listOf(
            "Walk to the kitchen, grab water, and come back with a clear head.",
            "Rest your eyes on something 20 feet away for 20 seconds.",
            "Ask yourself: will this feel good 15 minutes after I close it?",
            "Put the phone face-down and finish the next tiny step.",
        ),
    )
}
