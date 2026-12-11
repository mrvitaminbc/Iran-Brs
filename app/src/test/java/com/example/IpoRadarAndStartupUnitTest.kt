package com.example

import com.example.data.remote.OfflineSandboxMarketProvider
import com.example.data.remote.RawNewsRecord
import com.example.domain.IpoRadarEngine
import com.example.domain.JalaliDate
import com.example.domain.MarketClock
import com.example.domain.SignalAndRadarEngine
import com.example.model.IpoStatus
import com.example.model.NewsSourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IpoRadarAndStartupUnitTest {

    @Test
    fun `gregorianToJalali converts standard dates accurately`() {
        val j1 = MarketClock.gregorianToJalali(2026, 12, 11)
        assertEquals(JalaliDate(1405, 9, 20), j1)

        val jNowruz = MarketClock.gregorianToJalali(2026, 3, 21)
        assertEquals(JalaliDate(1405, 1, 1), jNowruz)
    }

    @Test
    fun `ipoRadarEngine detects today upcoming recent excludes block trades and computes cash`() {
        val (rawItems, flows) = OfflineSandboxMarketProvider.buildRawMarket()
        val snapshots = rawItems.map { raw ->
            SignalAndRadarEngine.buildSnapshot(
                raw = raw,
                flow = flows[raw.insCode]!!,
                sparkline = OfflineSandboxMarketProvider
                    .buildHistoricalCandles(raw.insCode, raw.lastPrice)
                    .takeLast(12)
                    .map { it.close }
            )
        }

        val today = JalaliDate(1405, 9, 20)
        val records = listOf(
            RawNewsRecord(
                title = "اطلاعیه ناظر: عرضه اولیه سهام شرکت دانش‌بنیان (فولاد) امروز به روش ثبت سفارش",
                summary = "عرضه اولیه در تاریخ ۱۴۰۵/۰۹/۲۰ با دامنه قیمت ۲,۸۵۰ تا ۳,۰۰۰ ریال و حداکثر ۱,۰۰۰ سهم برای هر کد حقیقی.",
                publishDateTime = "امروز ۰۸:۴۰",
                source = NewsSourceKind.SUPERVISOR,
                explicitSymbol = "فولاد"
            ),
            RawNewsRecord(
                title = "آگهی عرضه اولیه سهام شرکت صنعتی (سپارک) در فرابورس ایران",
                summary = "برگزار خواهد شد در تاریخ ۱۴۰۵/۰۹/۲۴ با دامنه قیمت ۴,۰۰۰ تا ۴,۵۰۰ ریال و سقف ۶۰۰ سهم به روش بوک‌بیلدینگ.",
                publishDateTime = "کدال • امروز",
                source = NewsSourceKind.CODAL,
                explicitSymbol = "سپارک",
                url = "https://codal.ir"
            ),
            RawNewsRecord(
                title = "اطلاعیه کدال: گزارش کشف قیمت و تخصیص عرضه اولیه (پارس‌انرژی) با قیمت ۳,۴۸۰ ریال",
                summary = "عرضه اولیه در تاریخ ۱۴۰۵/۰۹/۱۵ با تخصیص ۴۲۰ سهم به پایان رسید.",
                publishDateTime = "۱۴۰۵/۰۹/۱۵",
                source = NewsSourceKind.CODAL,
                explicitSymbol = "پارس‌انرژی"
            ),
            RawNewsRecord(
                title = "آگهی عرضه بلوکی سهام عمده مدیریتی شرکت نمونه در بورس",
                summary = "عرضه بلوکی عمده غیرمدیریتی در تاریخ ۱۴۰۵/۰۹/۲۴ انجام خواهد شد.",
                publishDateTime = "کدال",
                source = NewsSourceKind.CODAL,
                explicitSymbol = "بلوکی"
            )
        )

        val ipos = IpoRadarEngine.detectIpoOfferings(
            records = records,
            stocks = snapshots,
            todayJalali = today
        )

        assertEquals(3, ipos.size)

        val todayIpo = ipos.first { it.symbol == "فولاد" }
        assertEquals(IpoStatus.TODAY, todayIpo.status)
        assertNotNull(todayIpo.matchedInsCode)
        assertEquals("2,850 تا 3,000 ریال", todayIpo.priceRangeLabel)
        assertEquals("حداکثر 1,000 سهم", todayIpo.maxSharesPerPerson)
        assertEquals("نقدینگی ~300 هزار ت", todayIpo.estimatedCashLabel)

        val upcomingIpo = ipos.first { it.symbol == "سپارک" }
        assertEquals(IpoStatus.UPCOMING, upcomingIpo.status)
        assertEquals("فرابورس ایران", upcomingIpo.marketBoardFa)
        assertNull(upcomingIpo.matchedInsCode)

        val recentIpo = ipos.first { it.symbol == "پارس انرژی" }
        assertEquals(IpoStatus.RECENT, recentIpo.status)

        assertTrue("Block trades must be excluded", ipos.none { it.symbol == "بلوکی" })
    }

    @Test
    fun `sandbox news yields both today and upcoming IPO offerings`() {
        val news = OfflineSandboxMarketProvider.buildSandboxNews()
        val ipos = IpoRadarEngine.detectIpoOfferings(
            records = news,
            stocks = emptyList()
        )

        assertTrue("Expected at least 3 sandbox IPOs", ipos.size >= 3)
        assertTrue("Expected at least one TODAY IPO", ipos.any { it.status == IpoStatus.TODAY })
        assertTrue("Expected at least one UPCOMING IPO", ipos.any { it.status == IpoStatus.UPCOMING })
    }
}
