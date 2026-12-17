package com.ss2.cyrus.screens

data class Chapter(val year: Int, val title: List<String>, val tag: List<String>, val body: List<String>,
    val question: List<String>, val options: List<List<String>>, val answer: Int)

private fun p(fa: String, en: String) = listOf(fa, en)

val chapters = listOf(
    Chapter(559, p("آغاز راه", "Beginnings"), p("روایت و افسانه", "Legend"),
        p("کوروش، پسر کمبوجیه، حدود ۵۵۹ پ.م شاه اَنشان شد. هرودوت می‌گوید پدربزرگش آستیاگ فرمان قتلش را داد، اما چوپانی او را بزرگ کرد.",
          "Cyrus, son of Cambyses, became king of Anshan around 559 BC. Herodotus says his grandfather Astyages ordered his death, but a herdsman raised him."),
        p("طبق روایت، چه کسی کوروش را بزرگ کرد؟", "Who raised Cyrus in the legend?"),
        listOf(p("یک چوپان", "A herdsman"), p("یک کاهن", "A priest"), p("کرزوس", "Croesus")), 0),
    Chapter(550, p("فتح ماد", "Conquest of Media"), p("تاریخی", "History"),
        p("کوروش بر آستیاگ پیروز شد و هگمتانه را گرفت. ماد و پارس زیر یک فرمانروا آمدند.",
          "Cyrus defeated Astyages and took Ecbatana, uniting Media and Persia."),
        p("پایتخت ماد کجا بود؟", "What was the Median capital?"),
        listOf(p("سارد", "Sardis"), p("هگمتانه", "Ecbatana"), p("بابل", "Babylon")), 1),
    Chapter(546, p("لیدیه", "Lydia"), p("تاریخی", "History"),
        p("پس از نبرد با کرزوس، سارد گشوده شد و راه آسیای صغیر باز شد.",
          "After war with Croesus, Sardis fell and Asia Minor opened to Persia."),
        p("پادشاه لیدیه که بود؟", "Who ruled Lydia?"),
        listOf(p("نبونید", "Nabonidus"), p("آستیاگ", "Astyages"), p("کرزوس", "Croesus")), 2),
    Chapter(539, p("بابل", "Babylon"), p("تاریخی", "History"),
        p("پس از نبرد اوپیس، سپاه پارس تقریباً بی‌جنگ وارد بابل شد. کوروش به تبعیدیان اجازهٔ بازگشت داد.",
          "After Opis, the Persian army entered Babylon almost without a fight. Cyrus let exiles return."),
        p("شاه بابل که بود؟", "Who was king of Babylon?"),
        listOf(p("نبونید", "Nabonidus"), p("کمبوجیه", "Cambyses"), p("داریوش", "Darius")), 0),
    Chapter(530, p("پایان و میراث", "Death and legacy"), p("روایت‌ها گوناگون", "Accounts differ"),
        p("کوروش در ۵۳۰ پ.م درگذشت. هرودوت از مرگ در جنگ با ماساگت‌ها و گزنفون از مرگ طبیعی می‌گوید. آرامگاهش در پاسارگاد است.",
          "Cyrus died in 530 BC. Herodotus reports death fighting the Massagetae; Xenophon, a natural death. His tomb is at Pasargadae."),
        p("آرامگاه کوروش کجاست؟", "Where is his tomb?"),
        listOf(p("شوش", "Susa"), p("پاسارگاد", "Pasargadae"), p("تخت جمشید", "Persepolis")), 1),
)
