package app.tiffin.launcher

import android.content.pm.ApplicationInfo
import java.util.concurrent.ConcurrentHashMap

/**
 * Which shelf an app starts on, by what the app does. Well-known apps are listed by package; for the rest the name of
 * the app and the category it reports to Android decide, with Utilities as the last resort. New installs go through the
 * same rules. An app the user moved by hand never gets here: [ShelfModel] keeps those choices.
 */
object Categories {
    const val AI = "ai"
    const val MESSAGES = "messages"
    const val SOCIAL = "social"
    const val MONEY = "money"
    const val SHOPPING = "shopping"
    const val TRAVEL = "travel"
    const val FAITH = "faith"
    const val LEARNING = "learning"
    const val LANGUAGE = "language"
    const val READING = "reading"
    const val HEALTH = "health"
    const val MEDIA = "media"
    const val GAMES = "games"
    const val PHONE = "phone"
    const val WORK = ShelfModel.WORK
    const val UTILITIES = ShelfModel.UTILITIES

    /** The built-in shelves in the order they start in. */
    val SHELVES = listOf(
        ShelfModel.MOST to "Most used", WORK to "Productivity", AI to "AI", MESSAGES to "Messages & calls", SOCIAL to "Social",
        MONEY to "Money", SHOPPING to "Shopping & food", TRAVEL to "Travel & maps", FAITH to "Faith", LEARNING to "Learning",
        LANGUAGE to "Language", READING to "Reading & news", HEALTH to "Health", MEDIA to "Media", GAMES to "Games",
        PHONE to "Phone & settings", UTILITIES to "Utilities"
    )

    private val seen = ConcurrentHashMap<String, String>()

    fun of(e: AppEntry): String {
        val i = e.info.applicationInfo
        return seen.getOrPut("${e.pkg}|${i.category}|${e.label}") { of(e.pkg, e.label, i.category, i.flags and ApplicationInfo.FLAG_SYSTEM != 0) }
    }

    fun of(pkg: String, label: String, category: Int, system: Boolean): String {
        exact[pkg]?.let { return it }
        val name = tokens(label) + tokens(label.replace(Regex("(\\p{Ll})(\\p{Lu})"), "$1 $2"))   // PhotoMath is also "photo math"
        if (gameTool(name, system)) return PHONE
        return when (category) {
            ApplicationInfo.CATEGORY_GAME -> GAMES
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE ->
            word(name)?.takeIf { it == FAITH || it == LANGUAGE || it == PHONE } ?: MEDIA
            // Mail, call and browser apps often report "social" as well.
            ApplicationInfo.CATEGORY_SOCIAL -> word(name)?.takeIf { it == MESSAGES || it == AI || it == UTILITIES } ?: SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> READING
            ApplicationInfo.CATEGORY_MAPS -> TRAVEL
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> UTILITIES
            // Banks, chat assistants and many others report "productivity", so what they are called counts first.
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> word(name) ?: word(ids(pkg)) ?: WORK
            else -> word(name) ?: word(ids(pkg)) ?: if (system && makers.any { pkg.startsWith(it) }) PHONE else UTILITIES
        }
    }

    private fun tokens(s: String) = s.lowercase().split(Regex("[^\\p{L}0-9]+")).filter { it.isNotEmpty() }.toSet()

    /** The words in a package name. App builders put their own name in front, such as "appinventor.ai_name", which says nothing about the app. */
    private fun ids(pkg: String) = tokens(pkg.replace(Regex("^(appinventor\\.ai_|io\\.kodular\\.|com\\.andromo\\.|com\\.appsgeyser\\.|com\\.wix\\.)[^.]*"), ""))

    /** Boosters and game launchers that come with the phone are tools, not games. */
    private fun gameTool(name: Set<String>, system: Boolean): Boolean {
        if (name.none { it == "game" || it == "games" || it == "gaming" }) return false
        return name.any { it == "booster" || it == "turbo" || it == "optimizer" || it == "tuner" } ||
            system && name.any { it == "launcher" || it == "space" || it == "hub" || it == "center" || it == "centre" || it == "tools" || it == "plugins" || it == "mode" }
    }

    /** The shelf the words in a name point to, or null when they say nothing. The first rule that fits wins. */
    private fun word(t: Set<String>): String? {
        if (t.any { it in TONGUES } && t.any { it in TEACH }) return LANGUAGE
        return rules.firstOrNull { r -> t.any { w -> w in r.words || r.parts.any { w.contains(it) } } }?.shelf
    }

    private class Rule(val shelf: String, words: String, parts: String = "") {
        val words = list(words).toSet()
        val parts = list(parts)
    }

    private fun list(s: String) = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** Built into the phone: what these makers ship and no other rule knows is part of the phone. */
    private val makers = list("""com.android. com.samsung. com.sec. com.miui. com.xiaomi. com.mi. com.huawei. com.hihonor. com.oppo. com.coloros. com.heytap.
        com.oneplus. net.oneplus. com.vivo. com.bbk. com.motorola. com.lge. com.sonymobile. com.sony. com.asus. com.transsion. com.tecno. com.infinix.
        com.nothing. com.realme. com.zte. com.hmdglobal. com.tcl. com.lenovo.""")

    private val TEACH = list("learn learning speak speaking lesson lessons course study words phrases conversation listening grammar").toSet()
    private val TONGUES = list("""english spanish french german italian portuguese arabic japanese korean chinese mandarin russian hindi urdu turkish dutch
        swedish polish greek hebrew latin swahili yoruba hausa igbo vietnamese thai indonesian ielts toefl""").toSet()

    private val rules = listOf(
        Rule(FAITH, "hadith prayer prayers islam islamic athan azan adhan church rosary gospel dua torah gita", "quran muslim bible"),
        Rule(LANGUAGE, "translate translator translation language languages vocabulary thesaurus lexicon", "dictionary"),
        Rule(AI, "claude gemini copilot grok chatbot deepseek llm", "gpt"),
        Rule(MESSAGES, "mail email gmail hotmail protonmail sms mms messages messaging messenger dialer dialler contacts caller inbox chat"),
        Rule(MONEY, """banco banque banca banka wallet money pay payment payments finance financial finances invoice invoices budget budgeting expense
            expenses bill bills split invest investing investment investments investor stocks trading trader forex crypto bitcoin loan loans savings
            insurance tax taxes cash credit""", "bank"),
        Rule(UTILITIES, "authenticator proxy torrent password passwords antivirus qr barcode", "vpn browser"),
        Rule(PHONE, "clock alarm calendar files filemanager settings theme themes carrier telecom", "calculator keyboard wallpaper launcher"),
        Rule(WORK, """pdf docs doc document documents office excel spreadsheet spreadsheets notes note notepad notebook slides presentation whiteboard
            meeting meetings conference project projects tasks todo cloud resume cv job jobs freelance crm ads workspace"""),
        Rule(SHOPPING, "shop shopping store food grocery groceries delivery restaurant restaurants pizza burger marketplace mall supermarket coupons deals"),
        Rule(TRAVEL, "taxi cab ride rides flight flights airline airlines airways hotel hotels travel trip trips maps navigation gps transit metro railway parking"),
        Rule(HEALTH, """health fitness workout workouts gym doctor medical medicine medicines pharmacy hospital clinic yoga meditation pregnancy period diet
            calorie calories nutrition pedometer sleep"""),
        Rule(LEARNING, """learn learning school university academy course courses study exam exams quiz flashcard flashcards tutor education classroom
            lessons training homework maths college student students"""),
        Rule(READING, "news newspaper magazine book books ebook ebooks reader novel novels manga comic comics webtoon library wiki encyclopedia"),
        Rule(MEDIA, """music video videos camera photo photos radio podcast podcasts player gallery movie movies film films tv stream streaming cinema song
            songs audio mp3 recorder football soccer sports anime"""),
        Rule(SOCIAL, "social dating friends community forum"),
        Rule(GAMES, "game games puzzle sudoku chess racing solitaire casino arcade ludo bingo crossword poker mahjong"),
        Rule(AI, "ai"),
    )

    private val exact: Map<String, String> = HashMap<String, String>().apply {
        fun on(shelf: String, pkgs: String) = list(pkgs).forEach { put(it, shelf) }
        // Docs, notes, projects, meetings, cloud storage, design, freelancing, ads
        on(WORK, """com.google.android.apps.docs com.google.android.apps.docs.editors.docs com.google.android.apps.docs.editors.sheets
            com.google.android.apps.docs.editors.slides com.google.android.keep com.google.android.apps.tasks com.google.android.apps.meetings
            com.google.android.apps.tachyon com.google.android.apps.dynamite com.google.android.apps.adwords com.google.android.apps.giant
            com.google.android.apps.searchconsole com.google.android.apps.vega com.google.android.apps.jam com.google.android.apps.adm.enterprise
            com.microsoft.office.word com.microsoft.office.excel com.microsoft.office.powerpoint com.microsoft.office.onenote com.microsoft.teams
            com.microsoft.skydrive com.microsoft.todos com.microsoft.planner com.microsoft.sharepoint com.microsoft.office.lens com.microsoft.whiteboard
            com.samsung.android.app.notes com.Slack com.asana.app com.trello com.basecamp.bc3 com.monday.monday com.clickup.app co.clickup.app
            com.atlassian.android.jira.core com.atlassian.confluence com.airtable.airtableandroid com.linear com.wrike com.todoist com.ticktick.task
            com.anydo com.evernote notion.id com.notion.id md.obsidian com.standardnotes com.simplenote com.automattic.simplenote com.zoho.notebook
            com.zoho.projects com.zoho.crm com.zoho.books com.miro com.mural com.figma.mirror com.canva.editor com.adobe.spark.post
            com.adobe.reader com.adobe.scan.android com.adobe.creativeapps.gather com.docusign.ink com.intsig.camscanner
            com.wps.moffice_eng cn.wps.moffice_eng com.infraware.office.link com.foxit.mobile.pdf.lite com.dropbox.android com.dropbox.paper com.box.android
            mega.privacy.android.app com.pcloud.pcloud com.degoo.android us.zoom.videomeetings com.webex.meetings com.cisco.webex.meetings
            com.gotomeeting com.logmein.gotoconnect com.fiverr.fiverr com.upwork.android.apps.main com.freelancer.android.messenger com.toptal
            com.linkedin.android com.linkedin.android.salesnavigator com.linkedin.recruiter com.indeed.android.jobsearch com.glassdoor.app
            com.facebook.adsmanager com.facebook.pages.app com.facebook.workchat com.facebook.work com.mailchimp.mailchimp com.hubspot.android
            com.salesforce.chatter com.zendesk.android com.intercom.intercomsdk com.shopify.mobile com.github.android com.gitlab.android
            com.calendly.app com.loom.android com.toggl.giskard com.clockify.mobile com.hootsuite.droid.full org.buffer.android com.wave.personal""")
        on(AI, """com.anthropic.claude com.openai.chatgpt com.google.android.apps.bard com.microsoft.copilot com.microsoft.office.officehubrow ai.x.grok
            ai.perplexity.app.android com.deepseek.chat com.poe.android ai.character.app com.mistral.chat ai.mistral.chat com.meta.ai
            com.facebook.stella com.quora.poe ai.inflection.pi com.larus.nova com.aliyun.tongyi com.moonshot.kimichat com.manus.im
            com.google.android.apps.labs.language.tailwind com.openai.sora com.suno.android ai.replika.app com.bing.chat com.huggingface.chat""")
        on(MESSAGES, """com.whatsapp com.whatsapp.w4b com.facebook.orca com.facebook.mlite org.telegram.messenger org.telegram.messenger.web org.telegram.plus
            org.thunderdog.challegram org.thoughtcrime.securesms com.viber.voip com.skype.raider com.imo.android.imoim jp.naver.line.android com.tencent.mm
            com.kakao.talk com.zing.zalo org.briarproject.briar.android network.loki.messenger ch.threema.app com.wire im.vector.app io.element.android.x
            com.google.android.apps.messaging com.samsung.android.messaging com.android.mms com.android.messaging com.textra com.truecaller com.callapp.contacts
            com.google.android.dialer com.samsung.android.dialer com.android.dialer com.android.phone com.google.android.contacts com.android.contacts
            com.samsung.android.app.contacts com.google.android.apps.googlevoice com.google.android.gm com.google.android.gm.lite com.microsoft.office.outlook
            com.samsung.android.email.provider com.yahoo.mobile.client.android.mail com.yahoo.mobile.client.android.mail.lite ch.protonmail.android
            com.zoho.mail com.fsck.k9 net.thunderbird.android com.readdle.spark me.bluemail.mail com.easilydo.mail com.aol.mobile.aolapp ru.yandex.mail
            ru.mail.mailapp de.gmx.mobile.android.mail de.web.mobile.android.mail com.tutao.tutanota com.superhuman.mail com.fastmail.app
            org.kman.AquaMail com.icq.mobile.client com.beeper.android com.groupme.android""")
        on(SOCIAL, """com.instagram.android com.instagram.lite com.instagram.barcelona com.facebook.katana com.facebook.lite com.twitter.android
            com.twitter.android.lite com.snapchat.android com.discord com.reddit.frontpage com.zhiliaoapp.musically com.zhiliaoapp.musically.go
            com.ss.android.ugc.trill com.pinterest com.tumblr com.bereal.ft com.quora.android com.bumble.app com.tinder co.hinge.app com.badoo.mobile
            com.okcupid.okcupid com.grindrapp.android xyz.blueskyweb.app org.joinmastodon.android com.vkontakte.android ru.ok.android com.weibo
            com.sina.weibo com.clubhouse.app com.nextdoor com.meetup com.lemon8 com.bd.nproject com.xingin.xhs com.ninegag.android.app com.imgur.mobile
            video.like sg.bigo.live com.linkedin.android.social com.andrewshu.android.reddit com.locket.Locket""")
        on(MONEY, """com.google.android.apps.walletnfcrel com.google.android.apps.nbu.paisa.user com.samsung.android.spay com.samsung.android.spaymini
            com.paypal.android.p2pmobile com.transferwise.android com.revolut.revolut com.squareup.cash com.venmo com.zellepay.zelle com.payoneer.android
            com.westernunion.moneytransferr3app.eu com.moneygram.mobile com.remitly.androidapp com.worldremit.android com.sendwave com.skrill.android
            com.moneybookers.skrillpayments com.neteller com.klarna.android com.afterpaymobile.us com.affirm.central com.n26.android2 de.number26.android
            com.monzo.android co.uk.getmondo com.starlingbank.android com.barclays.android.barclaysmobilebanking com.htsu.hsbcpersonalbanking
            uk.co.hsbc.hsbcukmobilebanking com.grppl.android.shell.CMBlloydsTSB73 com.rbs.mobile.android.natwest com.chase.sig.android com.infonow.bofa
            com.wf.wellsfargomobile com.citi.citimobile com.konylabs.capitalone com.americanexpress.android.acctsvcs.us com.discoverfinancial.mobile
            com.sofi.mobile com.chime com.robinhood.android com.webull.trade com.etoro.openbook com.schwab.mobile com.fidelity.android com.vanguard
            com.trading212.trading212 de.traderepublic.app com.tradingview.tradingviewapp com.binance.dev com.coinbase.android org.toshi com.kraken.invest.app
            com.kraken.trade com.gemini.android.app co.mona.android com.bybit.app com.okinc.okex.gp io.metamask com.wallet.crypto.trustapp piuk.blockchain.android
            com.ledger.live com.Splitwise.SplitwiseMobile com.mint com.youneedabudget.evergreen.app com.monarchmoney.mobile com.intuit.quickbooks
            com.intuit.turbotax.mobile com.stripe.android.dashboard com.squareup com.phonepe.app net.one97.paytm in.org.npci.upiapp com.dreamplug.androidapp
            com.mobikwik_new com.sbi.lotusintouch com.snapwork.hdfc com.csam.icici.bank.imobile com.axis.mobile com.zerodha.kite3 com.nextbillion.groww
            com.nu.production com.itau br.com.bradesco br.com.bb.android com.mercadopago.wallet br.com.intermedium com.picpay com.eg.android.AlipayGphone
            com.globe.gcash.android com.paymaya id.dana ovo.id com.gojek.gopay com.truemoney vn.momo.platform com.mservice.momotransfer
            com.safaricom.mpesa.lifestyle com.airtel.africa.money com.mtn.agent com.chippercash com.flutterwave.flybarter com.grey.app
            team.opay.pay com.transsnet.palmpay com.kudabank.app com.moniepoint.personal piggybankng.piggyvest com.cowrywise.android com.risevest
            com.risevest.app ng.bamboo.bamboo com.investbamboo
            com.gtbank.gtworldv1 com.gtbank.gtworldv2 com.accessbank.nextgen com.accessbank.accessmore com.sterling.onepay
            ng.com.fairmoney.fairmoney com.carbon.android com.wemabank.alat.prod com.fcmb.mobile com.fidelitybank.mobile com.stanbicibtc.mobile
            com.fnb.android za.co.fnb.connect.itt com.standardbank.sbg za.co.absa.bankingapp com.discovery.discoverybank com.capitecbank.capitecapp""")
        on(SHOPPING, """com.amazon.mShop.android.shopping in.amazon.mShop.android.shopping com.ebay.mobile com.alibaba.aliexpresshd com.alibaba.intl.android.apps.poseidon
            com.einnovation.temu com.zzkko com.etsy.android com.walmart.android com.target.ui com.costco.app.android com.bestbuy.android com.homedepot
            com.ikea.app.supply com.ingka.ikea.app com.hm.goe com.inditex.zara com.asos.app com.nike.omega com.adidas.app com.zalando.mobile de.zalando.mobile
            com.samsung.ecomm com.samsung.ecomm.global fr.vinted com.vinted com.poshmark.app com.offerup com.contextlogic.wish com.flipkart.android com.myntra.android
            com.meesho.supply com.mercadolibre com.shopee.id com.shopee.my com.shopee.ph com.shopee.sg com.shopee.th com.shopee.vn com.shopee.br
            com.lazada.android com.tokopedia.tkpd com.taobao.taobao com.jingdong.app.mall com.xunmeng.pinduoduo com.noon.buyerapp com.trendyol.trendyol
            com.jumia.android com.takealt com.takealot.takealot com.shopify.arrive com.amazon.aa.attribution
            com.ubercab.eats com.dd.doordash com.grubhub.android com.instacart.client com.deliveroo.orderapp com.justeat.app.uk com.takeaway.android
            com.global.foodpanda.android com.glovo com.bolt.deliveryclient com.application.zomato in.swiggy.android com.grofers.customerapp
            com.zeptoconsumerapp br.com.brainweb.ifood com.rappi.android com.talabat com.wolt.android com.getir com.yelp.android com.opentable
            com.toogoodtogo.consumer com.mcdonalds.app com.starbucks.mobilecard com.dominospizza com.yum.kfc com.burgerking""")
        on(TRAVEL, """com.google.android.apps.maps com.google.android.apps.mapslite com.google.earth com.google.android.street com.waze com.here.app.maps com.sygic.aura
            net.osmand net.osmand.plus app.organicmaps com.mapswithme.maps.pro ru.yandex.yandexmaps ru.yandex.yandexnavi com.citymapper.app.release com.moovit
            com.tranzmate com.what3words.android com.ubercab com.ubercab.driver me.lyft.android ee.mtakso.client ee.mtakso.driver sinet.startup.inDriver
            com.olacabs.customer com.rapido.passenger com.grabtaxi.passenger com.gojek.app com.careem.acma com.didiglobal.passenger ru.yandex.taxi taxi.android.client
            com.cabify.rider com.li.mobility com.limebike co.bird.android com.zipcar.android com.turo.android
            com.comuto com.airbnb.android com.booking com.agoda.mobile.consumer com.expedia.bookings com.hcom.android com.trivago com.vrbo.android
            com.tripadvisor.tripadvisor com.hopper.mountainview.play net.skyscanner.android.main com.kayak.android com.momondo.flightsearch com.oyo.consumer
            com.makemytrip com.goibibo cris.org.in.prs.ima ctrip.english com.tripit com.flightradar24free com.flightaware.android.liveFlightTracker
            com.delta.mobile.android com.united.mobile.android com.aa.android com.southwestairlines.mobile com.ryanair.cheapflights com.mttnow.droid.easyjet
            com.ba.mobile com.emirates.ek.android com.m.qr com.turkishairlines.mobile com.thetrainline com.contextlogic.trains de.hafas.android.db
            com.marriott.mrt com.hilton.android.hhonors com.garmin.android.apps.connectmobile.maps com.parkmobile""")
        on(FAITH, """com.greentech.quran com.quran.labs.androidquran com.tarteel.android com.bitsmedia.android.muslimpro
            com.athan com.guidedways.iQuran com.salah.pillars.prayertimes
            com.sirma.mobile.bible.android tv.bible.offline com.hallow.android org.jw.jwlibrary.mobile com.pray.network.church org.lds.ldssa""")
        on(LEARNING, """com.ichi2.anki com.quizlet.quizletandroid com.brainscape.mobile.portal com.duolingo.abc org.coursera.android org.edx.mobile com.udemy.android
            org.khanacademy.android com.linkedin.android.learning com.skillshare.Skillshare com.udacity.android com.pluralsight com.datacamp
            com.sololearn com.getmimo com.codecademy.learn com.brilliant.android org.brilliant.android com.microblink.photomath com.google.android.apps.classroom
            com.instructure.candroid com.blackboard.android.bbstudent com.moodle.moodlemobile com.kahoot.android no.mobitroll.kahoot.android com.google.socratic
            com.brainly com.chegg.mobile.consumer com.byjus.thelearningapp com.unacademy.unacademyapp xyz.penpencil.physicswala com.blinkslabs.blinkist.android
            com.getheadway com.ted.android com.masterclass com.mimo.android com.remind101 com.wolfram.android.alpha com.nasa""")
        // Language courses, dictionaries and translators
        on(LANGUAGE, """com.duolingo com.babbel.mobile.android.en com.busuu.android.enc com.memrise.android.memrisecompanion com.rosettastone.mobile.android.enspanish
            air.com.rosettastone.mobile.CoursePlayer com.pimsleur.pimsleur com.mondly com.atistudios.mondly.languages
            com.lingodeer com.drops.app com.languagedrops.drops.international com.hellotalk net.tandem com.italki.app com.preply com.cambly.cambly us.nobarriers.elsa
            com.speak.app com.clozemaster.v2 com.lingq livio.pack.lang.es_ES
            livio.pack.lang.fr_FR livio.pack.lang.de_DE livio.pack.lang.it_IT com.google.android.apps.translate com.deepl.mobiletranslator
            com.microsoft.translator ru.yandex.translate com.naver.labs.translator com.itranslate.itranslate com.reverso.context com.softissimo.reverso.context
            com.dictionary com.merriamwebster com.oup.gab.odquicksearch com.mobisystems.msdict.embedded.wireless.oxford.dictionaryofenglish
            livio.dictionary.gen com.pleco.chinesesystem com.grammarly.android.keyboard.learn org.freedictionary com.tfd.mobile.TfdSearch""")
        on(READING, """com.google.android.apps.magazines com.google.android.apps.books com.amazon.kindle com.kobobooks.android com.audible.application com.scribd.app.reader0
            com.storytel com.overdrive.mobile.android.libby com.goodreads com.substack.app com.medium.reader flipboard.app com.particlenews.newsbreak
            com.ideashower.readitlater.pro com.instapaper.android com.devhd.feedly com.feedly com.microsoft.amp.apps.bingnews jp.gocro.smartnews.android
            com.nytimes.android com.washingtonpost.rainbow com.guardian bbc.mobile.news.ww bbc.mobile.news.uk com.cnn.mobile.android.phone com.foxnews.android
            com.aljazeera.mobile com.reuters.android com.thomsonreuters.reuters mnn.Android wsj.reader_sp com.ft.news com.economist.lamarr com.bloomberg.android.plus
            com.eterno com.opera.app.news com.hatom.phoenix com.transsion.phoenix.news com.webtoon.mangazone com.naver.linewebtoon
            wp.wattpad com.tapas.tapasmedia com.marvel.unlimited jp.co.shueisha.mangaplus com.viz.wsj.android eu.kanade.tachiyomi app.mihon com.radishfiction
            org.wikipedia org.kiwix.kiwixmobile com.flyersoft.moonreader com.flyersoft.moonreaderp org.readera org.koreader.launcher""")
        on(HEALTH, """com.sec.android.app.shealth com.google.android.apps.fitness com.google.android.apps.healthdata com.fitbit.FitbitMobile com.hevy com.strava
            com.myfitnesspal.android com.nike.ntc com.nike.plusgps com.runtastic.android com.garmin.android.apps.connectmobile com.xiaomi.hm.health com.xiaomi.wearable
            com.huawei.health com.whoop.android com.ouraring.oura com.jefit.android je.fit com.stronglifts.app fitness.strong.app com.peloton.android.phone
            com.calm.android com.getsomeheadspace.android com.insighttimer com.northcube.sleepcycle com.urbandroid.sleep com.flo.health.period.tracker
            org.iggymedia.periodtracker com.clue.android com.helloclue com.noom com.yazio.android com.sillens.shapeupclub com.cronometer.android.gold
            com.medscape.android com.epocrates com.uptodate.android com.mdcalc.mdcalc
            com.webmd.android com.drugscom.app com.goodrx com.ada.app com.zocdoc.android com.practo.fabric com.medisafe.android.client epic.mychart.android
            com.nhs.online.nhsonline""")
        // Photos, camera, music, video, streaming, sport
        on(MEDIA, """com.google.android.apps.photos com.google.android.youtube com.google.android.apps.youtube.music com.google.android.apps.youtube.creator
            com.google.android.apps.youtube.kids com.google.android.GoogleCamera com.google.android.videos com.google.android.apps.podcasts com.google.android.apps.recorder
            com.sec.android.app.camera com.sec.android.gallery3d com.samsung.android.gallery.assistant.app com.samsung.android.app.cameraassistant
            com.samsung.android.app.galaxyraw com.samsung.android.imageenhancer com.samsung.android.video com.sec.android.app.music com.sec.android.app.voicenote
            com.samsung.android.app.sreminder.media com.sec.penup com.samsung.android.tvplus com.android.camera com.android.camera2 com.android.gallery3d com.miui.gallery
            com.spotify.music com.soundcloud.android com.apple.android.music com.amazon.mp3 deezer.android.app com.aspiro.tidal com.pandora.android com.audiomack
            com.boomplay.music.android com.transsnet.music com.anghami com.gaana com.jio.media.jiobeats com.shazam.android com.bandcamp.android com.clearchannel.iheartradio.controller
            tunein.player com.bandlab.bandlab fm.castbox.audiobook.radio.podcast au.com.shiftyjelly.pocketcasts com.bambuna.podcastaddict
            com.netflix.mediaclient com.amazon.avod.thirdpartyclient com.disney.disneyplus com.hulu.plus com.wbd.stream com.hbo.hbonow com.peacocktv.peacockandroid
            com.cbs.app com.apple.atve.androidtv.appletv com.crunchyroll.crunchyroid tv.twitch.android.app com.showmax.app com.dstvmobile.android com.tubitv
            tv.pluto.android com.plexapp.android com.stremio.one org.videolan.vlc com.mxtech.videoplayer.ad com.mxtech.videoplayer.pro com.vimeo.android.videoapp
            com.dailymotion.dailymotion com.bbc.iplayer.android bbc.iplayer.android uk.co.bbc.android.sounds com.iqiyi.i18n com.viki.android in.startv.hotstar com.jio.media.ondemand
            com.kick.mobile com.bilibili.app.in com.lemon.lvoverseas com.camerasideas.instashot com.nexstreaming.app.kinemasterfree com.vsco.cam com.adobe.lrmobile
            com.adobe.psmobile com.adobe.photoshop com.niksoftware.snapseed com.picsart.studio com.commsource.beautyplus com.facetune com.lightricks.facetune.free com.gopro.smarty
            com.livescore eu.livesport.FlashScore_com com.sofascore.results com.mobilefootie.wc2010 de.motain.iliga com.espn.score_center com.dazn
            com.imdb.mobile com.letterboxd.letterboxd com.mxplay com.audacy com.smule.singandroid com.giphy.messenger""")
        on(GAMES, """com.chess org.lichess.mobileapp org.lichess.mobileV2 com.easybrain.sudoku.android com.microsoft.microsoftsolitairecollection
            com.king.candycrushsaga com.king.candycrushsodasaga com.supercell.clashofclans com.supercell.clashroyale com.supercell.brawlstars com.supercell.hayday
            com.mojang.minecraftpe com.roblox.client com.activision.callofduty.shooter com.dts.freefireth com.dts.freefiremax com.tencent.ig com.pubg.imobile
            com.ea.gp.fifamobile jp.konami.pesam com.nianticlabs.pokemongo com.innersloth.spacemafia com.miHoYo.GenshinImpact com.HoYoverse.hkrpgoversea
            com.mobile.legends com.kiloo.subwaysurf com.imangi.templerun2 com.playrix.homescapes com.playrix.gardenscapes com.playrix.township com.dreamgames.royalmatch
            com.ludo.king com.outfit7.mytalkingtom2 com.rovio.baba com.nytimes.crossword com.zynga.words3 com.scopely.monopolygo com.gametion.ludokinggame
            com.ea.game.pvz2_row com.ea.games.simsfreeplay_row com.gameloft.android.ANMP.GloftA9HM com.fingersoft.hillclimb com.miniclip.eightballpool
            com.epicgames.fortnite com.blizzard.diablo.immortal com.matteljv.uno""")
        // Settings, clock, calendar, files, app stores, keyboards, themes, carriers, game tools
        on(PHONE, """com.android.settings com.android.stk com.android.vending com.sec.android.app.samsungapps com.samsung.android.voc com.samsung.android.app.tips
            com.sec.android.easyMover com.samsung.knox.securefolder com.samsung.android.app.find com.samsung.android.fmm com.google.android.apps.adm
            com.samsung.android.lool com.samsung.android.app.reminder com.sec.android.app.clockpackage com.google.android.deskclock com.android.deskclock
            com.samsung.android.calendar com.google.android.calendar com.android.calendar com.sec.android.app.popupcalculator com.google.android.calculator com.android.calculator2
            com.sec.android.app.myfiles com.google.android.apps.nbu.files com.google.android.documentsui com.android.documentsui com.mi.android.globalFileexplorer
            com.lonelycatgames.Xplore com.ghisler.android.TotalCommander com.alphainventor.filemanager com.cxinventor.file.explorer pl.solidexplorer2 nextapp.fx
            org.fdroid.fdroid com.aurora.store com.apkpure.aegon com.amazon.venezia com.huawei.appmarket com.xiaomi.mipicks com.heytap.market com.uptodown
            com.google.android.inputmethod.latin com.touchtype.swiftkey com.samsung.android.honeyboard com.samsung.android.keyscafe com.grammarly.android.keyboard
            com.samsung.android.goodlock com.samsung.android.themedesigner com.samsung.android.themestore com.samsung.android.wonderland.wallpaper
            net.zedge.android com.backdrops.wallpapers com.google.android.apps.wallpaper com.google.android.apps.nexuslauncher com.teslacoilsw.launcher
            com.actionlauncher.playstore com.microsoft.launcher bitpit.launcher com.novalauncher.prime org.kustom.widget org.kustom.wallpaper
            com.samsung.android.game.gamehome com.samsung.android.game.gametools com.samsung.android.game.honeyplayplus com.samsung.android.game.gos com.google.android.play.games
            com.miui.securitycenter com.google.android.apps.wellbeing com.google.android.apps.safetyhub com.google.android.apps.pixel.support com.google.android.apps.tips
            com.myairtelapp com.jio.myjio com.vodafone.myvodafone
            com.mventus.selfcare.activity com.vzw.hss.myverizon com.att.myWireless com.tmobile.pr.mytmobile com.tmobile.tuesdays uk.co.o2.android.myo2 com.ee.selfserve
            com.safaricom.mysafaricom com.orange.mysosh com.orange.orangeetmoi de.telekom.android.customercenter com.vodacom.mobile""")
        // VPNs, passwords, file sharing, browsers, automation, smart home
        on(UTILITIES, """com.android.chrome com.chrome.beta com.google.android.googlequicksearchbox com.google.ar.lens com.sec.android.app.sbrowser com.sec.android.app.sbrowser.beta
            org.mozilla.firefox org.mozilla.focus org.mozilla.fenix com.brave.browser com.microsoft.emmx com.opera.browser com.opera.mini.native com.opera.gx com.vivaldi.browser
            com.duckduckgo.mobile.android com.kiwibrowser.browser org.torproject.torbrowser org.torproject.android com.UCMobile.intl com.microsoft.bing com.ecosia.android
            com.transsion.phoenix com.yandex.browser ru.yandex.searchplugin com.nordvpn.android com.expressvpn.vpn com.surfshark.vpnclient.android ch.protonvpn.android
            net.mullvad.mullvadvpn com.kaspersky.security.cloud com.cloudflare.onedotonedotonedotone com.wireguard.android
            com.tailscale.ipn com.v2ray.ang com.psiphon3 com.psiphon3.subscription hotspotshield.android.vpn free.vpn.unblock.proxy.turbovpn com.windscribe.vpn
            com.google.android.apps.authenticator2 com.azure.authenticator com.authy.authy com.duosecurity.duomobile com.beemdevelopment.aegis com.x8bit.bitwarden
            com.agilebits.onepassword com.onepassword.android com.lastpass.lpandroid com.dashlane proton.android.pass keepass2android.keepass2android com.kunzisoft.keepass.free
            com.samsung.android.samsungpass cn.xender com.lenovo.anyshare.gps com.mi.android.midrop com.estmob.android.sendanywhere org.localsend.localsend_app
            com.snapdrop com.pushbullet.android com.rarlab.rar ru.zdevs.zarchiver com.winzip.android com.utorrent.client com.bittorrent.client org.proninyaroslav.libretorrent
            com.arlosoft.macrodroid net.dinglisch.android.taskerm com.ifttt.ifttt com.llamalab.automate com.samsung.android.app.routines com.samsung.android.app.routineplus
            com.elgato.streamdeck moe.shizuku.privileged.api
            com.termux com.stayfocused com.forestapp cc.forestapp com.google.audio.hearing.visualization.accessibility.scribe com.google.android.marvin.talkback
            com.amazon.dee.app com.google.android.apps.chromecast.app com.samsung.android.oneconnect com.tplink.iot com.tplink.kasa_android com.tuya.smart com.tuya.smartlife
            com.signify.hue.flowtype com.philips.lighting.hue2 com.xiaomi.smarthome com.ring.answering com.teamviewer.teamviewer.market.mobile com.teamviewer.quicksupport.market
            com.anydesk.anydeskandroid com.microsoft.rdc.androidx com.realvnc.viewer.android com.accuweather.android com.weather.Weather com.sec.android.daemonapp
            org.speedtest com.ookla.speedtest org.zwanoo.android.speedtest com.piriform.ccleaner com.avast.android.mobilesecurity com.lookout com.hp.printercontrol""")
        for ((shelf, pkgs) in Flavor.APPS) on(shelf, pkgs)
    }
}
