package com.example.domain

enum class EducationCategory(val titleFa: String, val shortFa: String) {
    ALL("همه موضوعات", "همه"),
    BASICS("مفاهیم پایه و تابلو", "پایه"),
    TAPE_READING("تابلوخوانی و پول هوشمند", "تابلوخوانی"),
    TECHNICAL("تحلیل تکنیکال و نمودار", "تکنیکال"),
    FUNDAMENTAL("تحلیل بنیادی و نسبت‌ها", "بنیادی"),
    RISK("مدیریت ریسک و روانشناسی", "ریسک")
}

enum class EducationDifficulty(val titleFa: String) {
    BEGINNER("مقدماتی"),
    INTERMEDIATE("متوسط"),
    ADVANCED("پیشرفته")
}

data class EducationTopic(
    val id: String,
    val titleFa: String,
    val englishTerm: String,
    val category: EducationCategory,
    val difficulty: EducationDifficulty,
    val summary: String,
    val explanation: String,
    val formulaOrExample: String? = null,
    val appTip: String
)

object EducationCurriculum {

    val topics: List<EducationTopic> = listOf(
        // 1. BASICS
        EducationTopic(
            id = "last_vs_closing",
            titleFa = "قیمت آخرین معامله و قیمت پایانی",
            englishTerm = "Last Price vs Closing Price",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "تفاوت قیمت لحظه‌ای آخرین معامله با میانگین موزون کل معاملات روزانه.",
            explanation = "قیمت آخرین معامله (pl) نرخی است که آخرین معامله در بازار روی آن انجام شده است، اما قیمت پایانی (pc) میانگین موزون تمام معاملات روز است و در صورتی که حجم معاملات به حجم مبنا برسد، مبنای محاسبه بازه مجاز روز بعد خواهد بود.",
            formulaOrExample = "اگر پایانی ۳٪+ و آخرین معامله ۵٪+ باشد، تقاضا در انتهای بازار تقویت شده است (واگرایی مثبت تیک یا Tick Divergence).",
            appTip = "در کارت‌های بخش «نبض بازار» و صفحه جزئیات نماد، اختلاف این دو قیمت با درصد «واگرایی تیک» نمایش داده می‌شود."
        ),
        EducationTopic(
            id = "buy_sell_queue",
            titleFa = "صف خرید و صف فروش",
            englishTerm = "Buy / Sell Queue (Limit Up / Down)",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "قفل شدن نماد در سقف یا کف دامنه نوسان روزانه با نبود عرضه‌کننده یا خریدار.",
            explanation = "وقتی تمام سفارش‌های ردیف اول خرید روی سقف قیمت مجاز روزانه باشند و هیچ فروشنده‌ای وجود نداشته باشد، نماد «صف خرید» است. برعکس، وقتی فروشندگان روی کف مجاز بدون خریدار بمانند، نماد «صف فروش» دارد.",
            formulaOrExample = "ارزش صف خرید = حجم ردیف اول خرید × قیمت سقف مجاز",
            appTip = "بخش «تحلیل صف‌های خرید» همه صف‌ها را در کل بازارها شناسایی و از نظر تداوم چندروزه و قدرت خریدار بررسی می‌کند."
        ),
        EducationTopic(
            id = "base_volume",
            titleFa = "حجم مبنا",
            englishTerm = "Base Volume",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "حداقل تعداد سهمی که باید معامله شود تا قیمت پایانی تمام نوسان روز را جذب کند.",
            explanation = "در بورس تهران برای جلوگیری از نوسان‌سازی مصنوعی، قانون حجم مبنا تعیین شده است. اگر حجم معاملات روز کمتر از حجم مبنا باشد، قیمت پایانی به نسبت کمتر جابه‌جا می‌شود.",
            formulaOrExample = "درصد پر شدن مبنا = (حجم معاملات روز ÷ حجم مبنا) × ۱۰۰",
            appTip = "در صفحه جزئیات نماد، نسبت حجم روز به میانگین ۳۰ روزه و حجم مبنا برای کشف جهش حجم واقعی مقایسه می‌شود."
        ),
        EducationTopic(
            id = "total_vs_equal_index",
            titleFa = "شاخص کل و شاخص هم‌وزن",
            englishTerm = "TEDPIX vs Equal-Weighted Index",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "شاخص کل تحت تأثیر شرکت‌های بزرگ است اما هم‌وزن نبض کل سهام را نشان می‌دهد.",
            explanation = "اگر شرکت‌های بزرگ و کامودیتی‌محور (مانند فولاد و فملی) رشد کنند، شاخص کل بالا می‌رود حتی اگر بیشتر سهم‌های کوچک منفی باشند. شاخص هم‌وزن به تمام شرکت‌ها وزن برابر می‌دهد و تصویر واقعی‌تری از کلیت بازار ارائه می‌کند.",
            formulaOrExample = "صعود هم‌زمان هر دو شاخص = روند سالم و فراگیر؛ صعود فقط شاخص کل = تمرکز پول در شاخص‌سازها",
            appTip = "در بالای «داشبورد بازار» هر دو شاخص و نسبت تعداد نمادهای مثبت به منفی کنار هم قرار دارند."
        ),
        EducationTopic(
            id = "market_boards",
            titleFa = "تالارها و بازارهای بورس ایران",
            englishTerm = "Bourse / Farabourse / Payeh / ETF",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "آشنایی با بورس، فرابورس، بازار پایه، صندوق‌ها (ETF)، حق تقدم و اختیار معامله.",
            explanation = "شرکت‌های بزرگ‌تر در بورس تهران و فرابورس معامله می‌شوند. بازار پایه (زرد، نارنجی، قرمز) ریسک بالاتر و دامنه نوسان محدودتری دارد. صندوق‌های ETF (سهامی، درآمد ثابت، طلا) برای سرمایه‌گذاری غیرمستقیم و اختیار معامله (آپشن) ابزار اهرمی پرریسک است.",
            formulaOrExample = "حق تقدم با پسوند «ح» و اختیار خرید با پیشوند «ض» و اختیار فروش با «ط» شناخته می‌شوند.",
            appTip = "در بخش «بیشترین رشد» داشبورد، اختیار معاملات و حق تقدم‌ها به‌صورت خودکار جدا می‌شوند تا رتبه‌بندی سهام مخدوش نشود."
        ),
        EducationTopic(
            id = "reopening_percent",
            titleFa = "درصدهای جهشی در بازگشایی و خطای داده",
            englishTerm = "Reopening Volatility & Price Adjustment",
            category = EducationCategory.BASICS,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "چرا گاهی نمادی درصد رشد غیرعادی نشان می‌دهد و چگونه داده خراب تشخیص داده می‌شود؟",
            explanation = "بعد از مجمع سالانه، تقسیم سود یا افزایش سرمایه، نماد بدون دامنه نوسان بازگشایی می‌شود و ممکن است جهش ۱۵٪ تا ۸۰٪ واقعی داشته باشد. اما در فیدهای زنده گاهی قیمت دیروز (py) روی عدد غیرواقعی (مثل ۱ ریال) ثبت می‌شود که درصد رشد ساختگی چند صد هزار درصدی می‌سازد.",
            formulaOrExample = "بازده واقعی = ((قیمت امروز − قیمت دیروز تعدیل‌شده) ÷ قیمت دیروز تعدیل‌شده) × ۱۰۰",
            appTip = "موتور اعتبارسنجی برنامه، داده‌های قیمت دیروز نامعتبر را با برچسب «نیاز به بررسی» علامت‌گذاری و از رتبه‌بندی بیشترین رشد حذف می‌کند."
        ),

        // 2. TAPE READING & SMART MONEY
        EducationTopic(
            id = "buyer_power",
            titleFa = "قدرت خریدار حقیقی",
            englishTerm = "Buyer Power Ratio",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "نسبت سرانه خرید حقیقی به سرانه فروش حقیقی؛ کلیدی‌ترین شاخص تابلوخوانی.",
            explanation = "وقتی خریداران حقیقی با مبالغ بزرگ‌تر (تعداد کد کمتر، حجم بیشتر) خرید می‌کنند و فروشندگان خُرد با مبالغ کوچک‌تر می‌فروشند، قدرت خریدار بالای ۱ می‌شود. عدد بالای ۱.۵ نشان‌دهنده ورود پول جدی و بالای ۲ نشانه تقاضای بسیار قدرتمند است.",
            formulaOrExample = "سرانه خرید = ارزش خرید حقیقی ÷ تعداد خریداران حقیقی\nقدرت خریدار = سرانه خرید ÷ سرانه فروش",
            appTip = "می‌توانید بازار را در بخش «نبض بازار» بر اساس «بیشترین قدرت خریدار» مرتب کنید."
        ),
        EducationTopic(
            id = "smart_money_flow",
            titleFa = "ورود و خروج پول هوشمند (حقیقی)",
            englishTerm = "Net Individual Money Flow",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "اختلاف ارزش خرید حقیقی و فروش حقیقی در یک نماد یا کل بازار.",
            explanation = "در ادبیات بورس ایران، جابه‌جایی نقدینگی از کدهای حقوقی به حقیقی را «ورود پول حقیقی» می‌نامند. اگر این ورود هم‌زمان با افزایش قدرت خریدار، حجم بالا و روند چندروزه مثبت باشد، نشانه ورود پول هوشمند است.",
            formulaOrExample = "خالص پول حقیقی = ارزش خرید حقیقی − ارزش فروش حقیقی",
            appTip = "مقدار خالص ورود/خروج پول برای کل بازار و تک‌تک صنایع در «داشبورد» و «چرخش صنایع» نمایش داده می‌شود."
        ),
        EducationTopic(
            id = "code_to_code",
            titleFa = "کدبه‌کد حقوقی به حقیقی",
            englishTerm = "Institutional-to-Retail Block Transfer",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "انتقال سهم از سهامدار حقوقی به خریداران حقیقی با سرانه بالا.",
            explanation = "اگر در یک نماد درصد فروش حقوقی بالا باشد (مثلاً بالای ۲۸٪) و هم‌زمان سرانه خرید حقیقی بسیار سنگین و قدرت خریدار بالای ۱.۸ باشد، احتمالاً بازیگران عمده در حال جابه‌جایی سهم به کدهای حقیقی خود (حمایت و جمع‌آوری) هستند.",
            formulaOrExample = "فروش حقوقی ≥ ۲۸٪ + قدرت خریدار ≥ ۱.۸۵ + سرانه خرید بالا",
            appTip = "برنامه این الگو را به‌صورت خودکار با برچسب «کدبه‌کد» روی کارت نمادها علامت می‌زند."
        ),
        EducationTopic(
            id = "queue_break",
            titleFa = "صف‌شکنی و جمع‌آوری صف فروش",
            englishTerm = "Sell Queue Absorption / Break",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "تغییر سریع عمق بازار از فشار فروش سنگین به برتری خریداران.",
            explanation = "زمانی که یک نماد پس از صف فروش یا فشار سنگین عرضه، ناگهان با حجم بالا جمع‌آوری می‌شود و تقاضا بر عرضه غلبه می‌کند، یکی از قوی‌ترین نشانه‌های برگشت روند کوتاه‌مدت در تابلوخوانی شکل می‌گیرد.",
            formulaOrExample = "ارزش ۵ ردیف خرید پس از جمع‌آوری > ۱.۳ × ارزش ۵ ردیف فروش",
            appTip = "از فیلتر «کدبه‌کد / صف‌شکنی» در نبض بازار برای شکار این لحظات استفاده کنید."
        ),
        EducationTopic(
            id = "order_book_depth",
            titleFa = "عمق ۵ ردیف مظنه و سفارش فیک",
            englishTerm = "Order Book Depth & Spoofing",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.ADVANCED,
            summary = "تحلیل سفارش‌های خرید و فروش در ۵ ردیف برتر و تشخیص دیوارهای سفارش صوری.",
            explanation = "وجود حجم‌های بزرگ خرید در ردیف‌های پایین‌تر همیشه نشانه حمایت واقعی نیست؛ برخی بازیگران برای تشویق دیگران به خرید، سفارش بزرگ می‌گذارند و پیش از معامله آن را حذف می‌کنند (Spoofing یا اردر فیک).",
            formulaOrExample = "حذف ناگهانی >۶۰٪ سفارش خرید در دقایق نزدیک به مقاومت = هشدار اردر فیک",
            appTip = "نمودار عمق ۵ ردیف سفارشات در تب جزئیات نماد نمایش داده می‌شود و در صورت حذف غیرعادی دیوار، هشدار «اردر مشکوک» ظاهر می‌گردد."
        ),
        EducationTopic(
            id = "multi_day_flow",
            titleFa = "تداوم جریان پول چندروزه",
            englishTerm = "Multi-Day Smart Money Persistence",
            category = EducationCategory.TAPE_READING,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "بررسی ۳ و ۵ روز اخیر برای تفکیک نوسان لحظه‌ای از انباشت واقعی.",
            explanation = "ورود پول فقط در یک روز می‌تواند اتفاقی باشد؛ اما ۳ تا ۵ روز متوالی خالص پول حقیقی مثبت با میانگین قدرت خریدار بالای ۱.۲۵ نشانه انباشت حرفه‌ای پیش از حرکت اصلی سهم است.",
            formulaOrExample = "مجموع خالص پول ۳ و ۵ روزه + تعداد روزهای متوالی ورود پول",
            appTip = "در صفحه جزئیات هر نماد، خلاصه جریان نقدینگی ۳ و ۵ روزه به‌صورت خودکار محاسبه می‌شود."
        ),

        // 3. TECHNICAL ANALYSIS & CHARTS
        EducationTopic(
            id = "candlestick_ohlc",
            titleFa = "کندل‌استیک (شمع ژاپنی) و OHLC",
            englishTerm = "Candlestick Chart (Open, High, Low, Close)",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "ساختار یک کندل: قیمت باز، بالا، پایین، پایانی و معنای سایه‌ها (شدو).",
            explanation = "کندل سبز (صعودی) یعنی قیمت پایانی بالاتر از قیمت باز شدن است و کندل قرمز یعنی پایین‌تر. بدنه نشان‌دهنده قدرت روند و سایه (شدو) بالایی یا پایینی نشان‌دهنده رد شدن قیمت توسط فروشندگان یا خریداران است.",
            formulaOrExample = "سایه بلند پایینی در کف روند نزولی (چکش) = ورود تقاضا و احتمال برگشت قیمت",
            appTip = "روی نمودار حرفه‌ای جزئیات نماد لمس یا درگ کنید تا اطلاعات کامل OHLCV و درصد تغییر هر کندل نمایش داده شود."
        ),
        EducationTopic(
            id = "support_resistance",
            titleFa = "حمایت، مقاومت و پیوت پوینت",
            englishTerm = "Support (S1), Resistance (R1) & Pivot",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "محدوده‌های قیمتی که در آن تقاضا مانع افت یا عرضه مانع رشد می‌شود.",
            explanation = "سطح حمایت (S1) کفی است که خریداران در آن فعال می‌شوند و مقاومت (R1) سقفی است که فروشندگان عرضه می‌کنند. شکست معتبر مقاومت با حجم بالا معمولاً آن را به حمایت جدید تبدیل می‌کند.",
            formulaOrExample = "Pivot = (High + Low + Close) ÷ 3\nR1 = 2×Pivot − Low  |  S1 = 2×Pivot − High",
            appTip = "با فعال کردن دکمه «حمایت / مقاومت» بالای نمودار، خطوط P، S1 و R1 مستقیماً روی کندل‌ها ترسیم می‌شوند."
        ),
        EducationTopic(
            id = "ema_sma",
            titleFa = "میانگین متحرک (EMA و SMA)",
            englishTerm = "Moving Averages (EMA 9/12/20/26, SMA 20)",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "تشخیص جهت روند و نقاط تقاطع صعودی یا نزولی.",
            explanation = "میانگین ساده (SMA) به همه روزها وزن برابر می‌دهد اما میانگین نمایی (EMA) به قیمت‌های جدیدتر حساس‌تر است. قرار گرفتن قیمت و EMA کوتاه‌مدت (مثل ۹ یا ۱۲) بالای EMA بلندمدت (۲۰ یا ۲۶) نشانه روند صعودی است.",
            formulaOrExample = "تقاطع طلایی (EMA9 رو به بالای EMA20) = سیگنال تقویت مومنتوم صعودی",
            appTip = "روی نمودار جزئیات نماد می‌توانید هم‌زمان EMA 9/20، EMA 12/26 و SMA 20 را روشن یا خاموش کنید."
        ),
        EducationTopic(
            id = "rsi_indicator",
            titleFa = "اندیکاتور RSI (شاخص قدرت نسبی)",
            englishTerm = "Relative Strength Index (RSI 14)",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "اسیلاتور سنجش مومنتوم بین ۰ تا ۱۰۰ برای تشخیص اشباع خرید و فروش.",
            explanation = "RSI زیر ۳۰ محدوده اشباع فروش (احتمال برگشت مثبت) و بالای ۷۰ محدوده اشباع خرید (احتیاط و احتمال اصلاح) است. در روندهای صعودی قوی، ماندن RSI بین ۵۰ تا ۷۰ طبیعی و نشانه قدرت است.",
            formulaOrExample = "RSI < 30: اشباع فروش  |  RSI ≈ 50: تعادل  |  RSI > 70: اشباع خرید",
            appTip = "در نمودار پایینی جزئیات نماد، نواحی ۳۰ و ۷۰ با رنگ سبز و قرمز ملایم مشخص شده‌اند."
        ),
        EducationTopic(
            id = "macd_indicator",
            titleFa = "اندیکاتور MACD و هیستوگرام",
            englishTerm = "MACD (12, 26, 9)",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "تشخیص قدرت روند و چرخش مومنتوم با دو خط و میله‌های هیستوگرام.",
            explanation = "خط MACD تفاضل EMA12 و EMA26 است. وقتی خط MACD بالای خط سیگنال (EMA9 خودش) قرار می‌گیرد و هیستوگرام سبز مثبت می‌شود، روند صعودی تقویت می‌شود.",
            formulaOrExample = "MACD = EMA(12) − EMA(26)  |  Histogram = MACD − Signal(9)",
            appTip = "از کلید «MACD» بالای نمودار استفاده کنید تا اسیلاتور پایین به هیستوگرام و خطوط MACD تبدیل شود."
        ),
        EducationTopic(
            id = "bollinger_bands",
            titleFa = "باندهای بولینگر و فشردگی (Squeeze)",
            englishTerm = "Bollinger Bands",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "سنجش نوسان بازار و شناسایی فنرهای جمع‌شده پیش از جهش قیمت.",
            explanation = "باندهای بولینگر با فاصله دو انحراف معیار بالا و پایین میانگین ۲۰ روزه رسم می‌شوند. هرگاه پهنای باند بسیار باریک شود (فشردگی/Squeeze)، معمولاً به‌زودی یک حرکت انفجاری صعودی یا نزولی اتفاق می‌افتد.",
            formulaOrExample = "فشردگی باند (< ۱۲٪) + جهش حجم خرید = الگوی آماده حرکت",
            appTip = "ابر بولینگر به‌صورت شفاف روی کندل‌ها نمایش داده می‌شود تا فشردگی را سریع ببینید."
        ),
        EducationTopic(
            id = "divergence",
            titleFa = "واگرایی معمولی و پنهان",
            englishTerm = "Bullish / Bearish Divergence",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.ADVANCED,
            summary = "ناسازگاری جهت حرکت قیمت با اندیکاتورهایی مثل RSI یا MACD.",
            explanation = "اگر قیمت کف پایین‌تر بزند اما RSI کف بالاتر بسازد (واگرایی مثبت)، یعنی قدرت فروشندگان رو به اتمام است. برعکس، سقف بالاتر قیمت با سقف پایین‌تر RSI (واگرایی منفی) هشدار اصلاح قیمت است.",
            formulaOrExample = "کف جدید قیمت + کف بالاتر RSI = واگرایی مثبت (هشدار برگشت صعودی)",
            appTip = "برنامه واگرایی‌های RSI و MACD را به‌صورت خودکار شناسایی کرده و خط آن‌ها را روی نمودار می‌کشد."
        ),
        EducationTopic(
            id = "volume_profile_poc",
            titleFa = "پروفایل حجم و نقطه کنترل (POC)",
            englishTerm = "Volume Profile & Point of Control",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.ADVANCED,
            summary = "نمایش بیشترین حجم معامله‌شده در هر سطح قیمتی (نه بر اساس زمان).",
            explanation = "برخلاف هیستوگرام پایین نمودار که حجم هر روز را نشان می‌دهد، پروفایل حجم در کنار نمودار مشخص می‌کند بیشترین معامله در کدام قیمت انجام شده است (POC). این سطح معمولاً مانند آهنربا یا حمایت/مقاومت بسیار قوی عمل می‌کند.",
            formulaOrExample = "محدوده ارزش (Value Area) شامل ۷۰٪ کل معاملات دوره انتخابی است.",
            appTip = "با فعال کردن دکمه «پروفایل حجم (POC)» خط طلایی نقطه کنترل را مستقیم روی نمودار ببینید."
        ),
        EducationTopic(
            id = "fibonacci",
            titleFa = "اصلاحی و اکستنشن فیبوناچی",
            englishTerm = "Fibonacci Retracement & Extension",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "نسبت‌های کلیدی ۳۸.۲٪، ۵۰٪ و ۶۱.۸٪ برای یافتن محدوده برگشت و اهداف رشد.",
            explanation = "در اصلاح یک موج صعودی، خریداران معمولاً روی نسبت‌های طلایی ۳۸.۲٪، ۵۰٪ یا ۶۱.۸٪ وارد می‌شوند. پس از پایان اصلاح، نسبت ۱۶۱.۸٪ یکی از اهداف قیمتی رایج موج بعدی است.",
            formulaOrExample = "سطح ۶۱.۸٪ (نسبت طلایی) معتبرترین حمایت اصلاحی در تحلیل کلاسیک است.",
            appTip = "با روشن کردن «فیبوناچی» در جزئیات نماد، سطوح بازگشتی و اکستنشن روی آخرین موج محاسبه و ترسیم می‌شوند."
        ),
        EducationTopic(
            id = "ichimoku",
            titleFa = "ابر کومو و ایچیموکو",
            englishTerm = "Ichimoku Cloud (Tenkan / Kijun / Kumo)",
            category = EducationCategory.TECHNICAL,
            difficulty = EducationDifficulty.ADVANCED,
            summary = "سیستم جامع تشخیص روند، حمایت/مقاومت و مومنتوم با یک نگاه.",
            explanation = "قرار گرفتن قیمت بالای ابر کومو نشانه روند صعودی و زیر ابر نشانه روند نزولی است. ضخامت ابر میزان قدرت حمایت یا مقاومت را نشان می‌دهد و داخل ابر معمولاً محدوده نوسانی و بی‌تصمیمی است.",
            formulaOrExample = "ابر سبز (Span A > Span B) = حمایت صعودی  |  ابر قرمز = مقاومت نزولی",
            appTip = "از کلید «ایچیموکو» در نوار بالای نمودار برای فعال‌سازی ابر کومو روی کندل‌ها استفاده کنید."
        ),

        // 4. FUNDAMENTAL ANALYSIS
        EducationTopic(
            id = "pe_ratio",
            titleFa = "نسبت P/E و مقایسه با P/E گروه",
            englishTerm = "Price-to-Earnings Ratio",
            category = EducationCategory.FUNDAMENTAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "مهم‌ترین معیار سنجش ارزانی یا گرانی سهم نسبت به سودآوری سالانه.",
            explanation = "P/E نشان می‌دهد سرمایه‌گذار چند برابر سود سالانه هر سهم را برای خرید آن پرداخت می‌کند. این عدد به تنهایی معنا ندارد و حتماً باید با میانگین P/E همان صنعت و رشد سود آینده مقایسه شود.",
            formulaOrExample = "P/E = قیمت پایانی سهم ÷ سود هر سهم (EPS)",
            appTip = "در «نبض بازار» می‌توانید نمادها را بر اساس «کمترین P/E» مرتب کنید تا سهم‌های بنیادی ارزان‌تر بالا بیایند."
        ),
        EducationTopic(
            id = "eps",
            titleFa = "سود هر سهم (EPS)",
            englishTerm = "Earnings Per Share (TTM)",
            category = EducationCategory.FUNDAMENTAL,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "میزان سود خالص شرکت به ازای هر برگه سهم در دوازده ماه اخیر.",
            explanation = "رشد پیوسته EPS در گزارش‌های فصلی و ماهانه نشانه بنیادی سالم شرکت است. EPS منفی یعنی شرکت زیان‌ده است و تحلیل آن صرفاً بر اساس P/E ممکن نیست.",
            formulaOrExample = "EPS = سود خالص شرکت ÷ تعداد کل سهام",
            appTip = "در ستون بنیادی جزئیات نماد، EPS و نسبت P/E به P/E صنعت به‌صورت عددی و امتیاز نمایش داده می‌شوند."
        ),
        EducationTopic(
            id = "etf_nav",
            titleFa = "NAV ابطال و حباب صندوق‌ها (ETF)",
            englishTerm = "Net Asset Value & Bubble %",
            category = EducationCategory.FUNDAMENTAL,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "ارزش واقعی هر واحد صندوق در مقایسه با قیمت معامله آن روی تابلو.",
            explanation = "اگر قیمت معامله صندوق بالاتر از NAV ابطال باشد، صندوق «حباب مثبت» (گران) دارد و اگر پایین‌تر باشد، «تخفیف» (فرصت خرید بهینه) محسوب می‌شود.",
            formulaOrExample = "درصد حباب = ((قیمت بازار − NAV ابطال) ÷ NAV ابطال) × ۱۰۰",
            appTip = "در کارت صندوق‌های ETF، برچسب سبز «تخفیف» یا زرد «حباب» به‌صورت خودکار محاسبه و نشان داده می‌شود."
        ),
        EducationTopic(
            id = "codal_notices",
            titleFa = "اطلاعیه‌های کدال و گزارش ماهانه",
            englishTerm = "CODAL Disclosures & Monthly Reports",
            category = EducationCategory.FUNDAMENTAL,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "مرجع رسمی اخبار مجامع، افزایش سرمایه، شفاف‌سازی و فروش ماهانه شرکت‌ها.",
            explanation = "گزارش فعالیت ماهانه نشان می‌دهد فروش واقعی شرکت نسبت به ماه قبل و سال قبل چقدر رشد کرده است. اطلاعیه‌های افزایش سرمایه، شفاف‌سازی و تصمیمات مجمع می‌توانند جهت سهم را به‌سرعت عوض کنند.",
            formulaOrExample = "رشد فروش مقداری و نرخی در گزارش ماهانه = محرک اصلی رشد بنیادی",
            appTip = "بخش «اخبار و کدال» اطلاعیه‌های مهم را تفکیک کرده و نمادهای دارای محرک خبری را مشخص می‌کند."
        ),

        // 5. RISK MANAGEMENT
        EducationTopic(
            id = "risk_reward",
            titleFa = "نسبت ریسک به ریوارد (R/R)",
            englishTerm = "Risk-to-Reward Ratio",
            category = EducationCategory.RISK,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "مقایسه سود احتمالی تا حد سود با ضرر احتمالی تا حد ضرر پیش از خرید.",
            explanation = "حتی اگر فقط ۵۰٪ معاملات شما سودده باشند، با نسبت ریسک به ریوارد ۱ به ۲ در بلندمدت برآیند بسیار مثبت خواهید داشت. معامله با R/R کمتر از ۱.۵ معمولاً از نظر ریاضی به‌صرفه نیست.",
            formulaOrExample = "R/R = (هدف قیمتی − قیمت ورود) ÷ (قیمت ورود − حد ضرر)",
            appTip = "در بخش «طرح معامله» هر نماد، خطوط ورود، حد ضرر (SL)، هدف ۱ (T1) و نسبت R/R آماده شده‌اند."
        ),
        EducationTopic(
            id = "stop_loss",
            titleFa = "حد ضرر و مدیریت حجم پوزیشن",
            englishTerm = "Stop-Loss & Position Sizing",
            category = EducationCategory.RISK,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "چگونه پیش از ورود مشخص کنیم در صورت خطا حداکثر چقدر ریسک می‌کنیم.",
            explanation = "قانون طلایی تریدرها این است که در هیچ معامله‌ای بیش از ۱٪ تا ۲٪ کل سرمایه را در معرض خطر نگذارید. اگر حد ضرر ۵٪ پایین‌تر باشد، حجم خرید را طوری تنظیم می‌کنید که کل ضرر از ۲٪ سرمایه بیشتر نشود.",
            formulaOrExample = "حداکثر تعداد سهم = (کل سرمایه × درصد ریسک مجاز) ÷ (قیمت ورود − حد ضرر)",
            appTip = "ماشین‌حساب مدیریت سرمایه در تب جزئیات نماد، دقیقاً تعداد سهم مجاز با احتساب کارمزد را محاسبه می‌کند."
        ),
        EducationTopic(
            id = "commission",
            titleFa = "کارمزد معاملات و نقطه سر‌به‌سر",
            englishTerm = "TSE Commission & Breakeven",
            category = EducationCategory.RISK,
            difficulty = EducationDifficulty.BEGINNER,
            summary = "هزینه خرید و فروش در بورس ایران که باید در محاسبه سود لحاظ شود.",
            explanation = "در بورس تهران کارمزد خرید و فروش سهام مجموعاً حدود ۱.۲۵٪ (برای صندوق‌های سهامی کمتر و درآمد ثابت بسیار ناچیز) است. بنابراین اگر سهامی را فقط ۱٪ بالاتر بفروشید، در عمل کمی ضرر کرده‌اید.",
            formulaOrExample = "نقطه سر‌به‌سر سهام ≈ قیمت خرید × ۱.۰۱۲۵",
            appTip = "در محاسبه‌گر سبد و بک‌تست استراتژی‌های برنامه، کارمزد رفت‌وبرگشت بورس به‌طور خودکار کسر می‌شود."
        ),
        EducationTopic(
            id = "fomo_discipline",
            titleFa = "کنترل هیجان و دوری از فومو (FOMO)",
            englishTerm = "Fear Of Missing Out & Trade Journal",
            category = EducationCategory.RISK,
            difficulty = EducationDifficulty.INTERMEDIATE,
            summary = "چرا خرید هیجانی در سقف صف خرید و فروش در کف صف فروش زیان‌بار است؟",
            explanation = "بسیاری از زیان‌های بورسی ناشی از ترس جا ماندن (خرید دیرهنگام پس از چند روز رشد) و ثبت نکردن دلیل معامله است. داشتن برنامه ورود، حد ضرر مشخص و ثبت معاملات در ژورنال، تصمیمات را منطقی و قابل‌بهبود می‌کند.",
            formulaOrExample = "هر معامله = دلیل ورود + حد ضرر مشخص + هدف قیمتی + ثبت در ژورنال",
            appTip = "از بخش «ژورنال معاملاتی» برای ثبت و تحلیل عملکرد واقعی تصمیمات خود استفاده کنید."
        )
    )

    fun filterTopics(
        query: String,
        category: EducationCategory,
        onlyBookmarked: Boolean = false,
        bookmarkedIds: Set<String> = emptySet()
    ): List<EducationTopic> {
        val normQuery = query.trim().lowercase()
        return topics.filter { topic ->
            val catMatch = category == EducationCategory.ALL || topic.category == category
            val bmMatch = !onlyBookmarked || topic.id in bookmarkedIds
            val queryMatch = normQuery.isEmpty() ||
                topic.titleFa.lowercase().contains(normQuery) ||
                topic.englishTerm.lowercase().contains(normQuery) ||
                topic.summary.lowercase().contains(normQuery) ||
                topic.explanation.lowercase().contains(normQuery) ||
                (topic.formulaOrExample?.lowercase()?.contains(normQuery) == true)
            catMatch && bmMatch && queryMatch
        }
    }
}
