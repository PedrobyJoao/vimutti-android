package com.vimutti

/** Curated foreground-app exemptions, matched by exact Android package ID. */
object IdleApps {
    // Store IDs: Google Play's ?id= or F-Droid's /packages/ URL.
    // Include separate store/paid builds and older installed apps.
    val MAP_APP_PKGS = setOf(
        // Open-source maps and outdoor navigation.
        "app.comaps", // CoMaps (standalone)
        "app.comaps.fdroid", // CoMaps (F-Droid)
        "app.comaps.google", // CoMaps (Google Play)
        "app.organicmaps", // Organic Maps
        "net.osmand", // OsmAnd
        "net.osmand.plus", // OsmAnd+ / OsmAnd~ (F-Droid)
        "net.osmand.dev", // OsmAnd development builds
        "org.navitproject.navit", // Navit
        "com.zoffcc.applications.zanavi", // ZANavi
        "mobi.maptrek", // Trekarta
        "net.cyclestreets", // CycleStreets
        "com.graphhopper.maps", // GraphHopper Maps
        "com.junjunguo.pocketmaps", // PocketMaps
        "app.fedilab.openmaps", // OpenMultiMaps
        "org.nitri.opentopo", // OpenTopoMap Viewer
        "org.osmdroid", // Open Map
        "ch.bailu.aat", // AAT Another Activity Tracker
        "de.storchp.opentracks.osmplugin", // OSM Dashboard
        "de.k3b.android.locationMapViewer", // Location Map Viewer
        "dev.samuelq.gpx", // Offline GPX

        // Road navigation and general maps.
        "com.google.android.apps.maps", // Google Maps
        "com.google.android.apps.mapslite", // Google Maps Go
        "com.google.android.apps.navlite", // Navigation for Maps Go (legacy)
        "com.google.earth", // Google Earth
        "com.waze", // Waze
        "com.here.app.maps", // HERE WeGo
        "com.tomtom.gplay.navapp", // TomTom GO
        "com.tomtom.speedcams.android.map", // TomTom / AmiGO
        "com.sygic.aura", // Sygic GPS Navigation
        "com.sygic.truck", // Sygic Truck & Caravan
        "com.generalmagic.magicearth", // Magic Earth
        "com.mapfactor.navigator", // MapFactor Navigator
        "com.mapswithme.maps.pro", // MAPS.ME
        "com.mapquest.android.ace", // MapQuest
        "com.alk.copilot.mapviewer", // CoPilot GPS
        "com.mmi.maps", // Mappls / MapmyIndia
        "com.huawei.maps.app", // Petal Maps
        "com.navfree.android.OSM.ALL", // Navmii
        "com.navitel", // Navitel
        "com.kurviger.app", // Kurviger
        "gr.talent.cruiser", // Cruiser
        "com.almica.alminav", // Alminav
        "app.offraid", // OffRaid
        "cityguide.probki.net", // CityGuide
        "ua.travelgps.navimaps", // Navi-Maps
        "net.probki.geonet", // GeoNET
        "ru.dublgis.dgismobile", // 2GIS
        "ru.yandex.yandexmaps", // Yandex Maps
        "ru.yandex.yandexnavi", // Yandex Navigator
        "com.baidu.BaiduMap", // Baidu Maps
        "com.autonavi.minimap", // Amap / Gaode Maps
        "com.tencent.map", // Tencent Maps
        "com.nhn.android.nmap", // NAVER Maps
        "net.daum.android.map", // KakaoMap
        "com.locnall.KimGiSa", // Kakao Navi
        "com.skt.tmap.ku", // TMAP

        // Hiking, trekking, topographic maps and cycling.
        "com.alltrails.alltrails", // AllTrails
        "com.trailbehind.android.gaiagps.pro", // Gaia GPS
        "com.wikiloc.wikilocandroid", // Wikiloc
        "de.komoot.android", // Komoot
        "com.outdooractive.Outdooractive", // Outdooractive
        "com.outdooractive.alpenverein", // alpenvereinaktiv
        "com.bergfex.tour", // bergfex
        "cz.seznam.mapy", // Mapy.com / Mapy.cz
        "menion.android.locus", // Locus Map
        "menion.android.locus.pro", // Locus Map Classic
        "com.orux.oruxmaps", // OruxMaps (standalone)
        "com.orux.oruxmapsDonate", // OruxMaps GP
        "psyberia.alpinequest.free", // AlpineQuest Lite
        "psyberia.alpinequest.full", // AlpineQuest
        "com.caltopo.android", // CalTopo
        "com.Avenza", // Avenza Maps
        "com.bodunov.galileo", // Guru Maps
        "com.bodunov.GalileoPro", // Guru Maps Pro
        "uk.rdzl.topo.gps", // Topo GPS
        "uk.co.ordnancesurvey.osmaps", // OS Maps
        "ch.admin.swisstopo", // swisstopo
        "org.visorando.android", // Visorando
        "com.atlasguides.guthook", // FarOut / Guthook
        "com.waymarkedtrails.hiiker", // HiiKER
        "onxmaps.backcountry", // onX Backcountry
        "onxmaps.offroad", // onX Offroad
        "onxmaps.hunt", // onX Hunt
        "com.pinkbike.trailforks", // Trailforks
        "com.hikingproject.android", // Hiking Project
        "com.mtbproject.android", // MTB Project
        "org.railstotrails.traillink", // TrailLink
        "com.openrunner.android", // OpenRunner
        "com.ridewithgps.mobile", // Ride with GPS
        "com.toursprung.bikemap", // Bikemap
        "com.umotional.bikeapp", // Cyclers
        "org.bikecityguide", // Bike Citizens
        "org.naviki", // Naviki
        "fr.geovelo", // Geovelo
        "com.geowiki.cycle_travel_android", // cycle.travel
        "de.afischer.aftrack", // AFTrack
        "quovadis.x.mobile", // QuoVadis X Mobile
        "com.garmin.android.apps.explore", // Garmin Explore
        "com.memorymap.mm2", // Memory-Map
        "com.compegps.twonav", // TwoNav 6
        "com.compegps.twonavfull", // TwoNav 5 Premium (legacy)
        "com.atlogis.sovietmaps.free", // Russian Topo Maps
        "com.atlogis.sovietmaps", // Russian Topo Maps Pro
        "com.atlogis.northamerica.free", // US Topo Maps
        "com.atlogis.northamerica", // US Topo Maps Pro (legacy)
        "com.crittermap.backcountrynavigator.license", // BackCountry Navigator PRO
        "com.crittermap.backcountrynavigator.xe", // BackCountry Navigator XE
        "com.augmentra.viewranger.android", // ViewRanger (legacy)
        "com.vecturagames.android.app.gpxviewer", // GPX Viewer
        "com.vecturagames.android.app.gpxviewer.pro", // GPX Pro
        "com.mountainmaps.mountainmaps", // Mountain Maps
        "net.hikingbook.hikingbook", // Hikingbook
    )

    val FINANCE_APP_PKGS = setOf(
        // Payments and wallets.
        "com.paypal.android.p2pmobile", // PayPal
        "com.venmo", // Venmo
        "com.squareup.cash", // Cash App
        "com.google.android.apps.walletnfcrel", // Google Wallet
        "com.samsung.android.spay", // Samsung Wallet

        // Europe and international banking.
        "com.revolut.revolut", // Revolut
        "com.transferwise.android", // Wise
        "de.number26.android", // N26
        "co.uk.getmondo", // Monzo
        "com.starlingbank.android", // Starling Bank
        "com.ing.mobile", // ING Netherlands
        "net.bnpparibas.mescomptes", // BNP Paribas (France)
        "es.bancosantander.apps", // Santander (Spain)

        // United States banking.
        "com.chase.sig.android", // Chase
        "com.infonow.bofa", // Bank of America
        "com.wf.wellsfargomobile", // Wells Fargo
        "com.citi.citimobile", // Citi Mobile (US)
        "com.konylabs.capitalone", // Capital One

        // Brazil and Latin America.
        "com.nu.production", // Nubank / Nu
        "com.itau", // Itaú
        "com.bradesco", // Bradesco
        "br.com.bb.android", // Banco do Brasil
        "br.com.intermedium", // Inter
        "br.com.gabba.Caixa", // CAIXA
        "com.santander.app", // Santander Brasil
        "br.gov.caixa.tem", // CAIXA Tem
        "com.picpay", // PicPay
        "com.mercadopago.wallet", // Mercado Pago
        "com.c6bank.app", // C6 Bank
        "br.com.uol.ps.myaccount", // PagBank
        "br.com.sicoobnet", // Sicoob
        "br.com.sicredimobi.smart", // Sicredi
        "br.com.sicredi.app", // Sicredi X
        "com.btg.pactual.banking", // BTG Pactual Banking
        "com.btg.pactual.digital.mobile", // BTG Pactual Investimentos
        "br.com.xp.carteira", // XP Investimentos
        "br.com.rico.mobile", // Rico
        "br.com.xpinc.clear.app.android", // Clear
        "br.com.neon", // Neon
        "com.recarga.recarga", // RecargaPay
        "br.com.bancopan.cartoes", // Banco PAN
        "br.com.bancobmg.bancodigital", // Banco Bmg
        "br.com.banrisul", // Banrisul
        "br.com.bradesco.next", // next
        "br.livetouch.safra.net", // Banco Safra

        // India banking and payments.
        "com.phonepe.app", // PhonePe
        "net.one97.paytm", // Paytm
        "com.google.android.apps.nbu.paisa.user", // Google Pay (India)
        "com.sbi.lotusintouch", // YONO SBI
        "com.hdfcbank.android.now", // HDFC Bank
        "com.csam.icici.bank.imobile", // ICICI Bank iMobile
        "com.axis.mobile", // Axis Mobile

        // Other regional banking and payments.
        "com.dbs.sg.dbsmbanking", // DBS digibank (Singapore)
        "com.dbs.sg.posbmbanking", // POSB digibank (Singapore)
        "com.ocbc.mobile", // OCBC Singapore
        "com.uob.mighty.app", // UOB TMRW
        "com.bca", // BCA mobile (Indonesia)
        "id.co.bri.brimo", // BRI BRImo (Indonesia)
        "com.globe.gcash.android", // GCash (Philippines)
        "com.paymaya", // Maya (Philippines)
        "com.eg.android.AlipayGphone", // Alipay
        "jp.ne.paypay.android.app", // PayPay (Japan)
        "com.safaricom.mpesa.lifestyle", // Safaricom M-PESA / My OneApp (Kenya)

        // Trading and investments.
        "com.robinhood.android", // Robinhood
        "com.fidelity.android", // Fidelity Investments
        "com.schwab.mobile", // Charles Schwab
        "atws.app", // Interactive Brokers: IBKR Mobile
        "com.avuscapital.trading212", // Trading 212
        "com.etoro.openbook", // eToro
        "com.zerodha.kite3", // Zerodha Kite
        "com.nextbillion.groww", // Groww

        // Crypto exchanges and wallets.
        "com.coinbase.android", // Coinbase
        "com.binance.dev", // Binance
        "com.kraken.invest.app", // Kraken
        "co.mona.android", // Crypto.com
        "com.wallet.crypto.trustapp", // Trust Wallet
        "io.metamask", // MetaMask
    )

    val TRANSPORT_APP_PKGS = setOf(
        // Taxis and ride-hailing.
        "com.ubercab", // Uber
        "com.grabtaxi.passenger", // Grab
        "com.taxis99", // 99
        "ee.mtakso.client", // Bolt
        "me.lyft.android", // Lyft
        "com.didiglobal.passenger", // DiDi Rider
        "com.sdu.didi.psnger", // DiDi China
        "sinet.startup.inDriver", // inDrive
        "com.gojek.app", // Gojek
        "com.careem.acma", // Careem
        "com.cabify.rider", // Cabify
        "com.olacabs.customer", // Ola
        "com.rapido.passenger", // Rapido
        "ru.yandex.taxi", // Yandex Go
        "com.kakao.taxi", // Kakao T
        "taxi.android.client", // Freenow
        "com.taxsee.taxsee", // Maxim
        "com.gettaxi.android", // Gett

        // Public transit, rail, coaches and carpooling.
        "com.thetransitapp.droid", // Transit
        "com.tranzmate", // Moovit
        "com.citymapper.app.release", // Citymapper
        "de.schildbach.oeffi", // Öffi
        "de.hafas.android.db", // DB Navigator
        "com.vsct.vsc.mobile.horaireetresa.android", // SNCF Connect
        "com.thetrainline", // Trainline
        "ch.sbb.mobile.android.b2c", // SBB Mobile
        "com.amtrak.rider", // Amtrak
        "cris.org.in.prs.ima", // IRCTC Rail Connect
        "jp.co.jorudan.nrkj", // Japan Transit Planner
        "de.flixbus.app", // FlixBus
        "com.comuto", // BlaBlaCar
        "com.goeuro.rosie", // Omio

        // Shared bikes and scooters.
        "com.limebike", // Lime
        "co.bird.android", // Bird
        "com.ridedott.rider", // Dott
        "de.nextbike", // nextbike
        "com.donkeyrepublic.bike.android", // Donkey Republic

        // Car sharing, rental and parking.
        "com.zc.android", // Zipcar
        "com.relayrides.android.relayrides", // Turo
        "com.sixt.reservation", // SIXT
        "net.easypark.android", // EasyPark
        "net.sharewire.parkmobilev2", // ParkMobile
        "com.paybyphone", // PayByPhone

        // Brazilian transit, tickets, bikes, tolls and vehicle services.
        "br.com.cittabus", // Cittamobi
        "com.autopass.orbi.top", // TOP - App de Transporte
        "br.com.autopass.top", // TOP (legacy)
        "br.com.embryo.rpc.android", // Ponto Certo Bilhete Único
        "com.riocardmais.autoatendimento", // Riocard Mais
        "br.com.buser.AppBuser", // Buser
        "com.clickbus.mobile", // ClickBus
        "pbsc.cyclefinder.tembici", // Bike Itaú
        "pbsc.cyclefinder.tembicinosponsor", // Tembici
        "com.semparar.semparar.minhaconta2018", // Sem Parar
        "br.com.conectcar", // ConectCar
        "br.com.zuldigital", // Zul+
        "com.localiza.mobile", // Localiza
        "br.com.appfactory.movida", // Movida
        "br.com.unidas.apprac.android", // Unidas
        "com.ubercab.driver", // Uber Driver
        "com.app99.driver", // 99 Motorista e Entregador
    )

    val UTILITY_APP_PKGS = setOf(
        // Android / AOSP; some manufacturers reuse these IDs.
        "com.android.phone", // Phone / telephony UI
        "com.android.dialer", // Phone
        "com.android.incallui", // In-call UI
        "com.android.contacts", // Contacts
        "com.android.deskclock", // Clock
        "com.android.calculator2", // Calculator
        "com.android.settings", // Settings
        "com.android.documentsui", // Files / document picker

        // Google.
        "com.google.android.dialer", // Phone by Google
        "com.google.android.contacts", // Contacts
        "com.google.android.deskclock", // Clock
        "com.google.android.calculator", // Calculator
        "com.google.android.documentsui", // Files / document picker
        "com.google.android.apps.nbu.files", // Files by Google

        // Samsung.
        "com.samsung.android.dialer", // Phone
        "com.samsung.android.incallui", // In-call UI
        "com.samsung.android.app.contacts", // Contacts
        "com.sec.android.app.clockpackage", // Clock
        "com.sec.android.app.popupcalculator", // Calculator
        "com.sec.android.app.myfiles", // My Files

        // Xiaomi.
        "com.miui.calculator", // Calculator
        "com.android.fileexplorer", // File Manager
        "com.mi.android.globalFileexplorer", // File Manager (global)

        // OnePlus and OPPO / ColorOS.
        "com.oneplus.dialer", // OnePlus Phone (legacy)
        "com.oneplus.contacts", // OnePlus Contacts (legacy)
        "com.oneplus.deskclock", // OnePlus Clock
        "com.oneplus.calculator", // OnePlus Calculator
        "com.oneplus.filemanager", // OnePlus File Manager
        "com.oplus.dialer", // ODialer (OPPO / OnePlus / realme)
        "com.coloros.alarmclock", // ColorOS Clock
        "com.coloros.calculator", // ColorOS Calculator
        "com.coloros.filemanager", // ColorOS My Files

        // Huawei.
        "com.huawei.deskclock", // Clock
        "com.huawei.calculator", // Calculator

        // Fossify.
        "org.fossify.phone", // Phone
        "org.fossify.contacts", // Contacts
        "org.fossify.clock", // Clock
        "org.fossify.math", // Calculator
        "org.fossify.filemanager", // File Manager

        // Simple Mobile Tools, including older installed versions.
        "com.simplemobiletools.dialer", // Simple Dialer
        "com.simplemobiletools.contacts.pro", // Simple Contacts Pro
        "com.simplemobiletools.clock", // Simple Clock
        "com.simplemobiletools.calculator", // Simple Calculator
        "com.simplemobiletools.filemanager.pro", // Simple File Manager Pro

        // Other focused utilities.
        "com.chooloo.www.koler", // Koler
        "com.goodwy.dialer", // Right Dialer
        "com.goodwy.contacts", // Right Contacts
        "com.bnyro.clock", // Clock You
        "com.darkempire78.opencalculator", // OpenCalc
        "me.zhanghai.android.files", // Material Files
        "com.amaze.filemanager", // Amaze File Manager
        "com.ghostsq.commander", // Ghost Commander
        "com.akylas.documentscanner", // OSS Document Scanner
        "de.markusfisch.android.binaryeye", // Binary Eye

        // Document tools commonly used in Brazil.
        "com.adobe.scan.android", // Adobe Scan
        "com.adobe.reader", // Adobe Acrobat Reader
        "com.intsig.camscanner", // CamScanner
        "com.ilovepdf.www", // iLovePDF
        "com.xodo.pdf.reader", // Xodo
    )

    val WORK_APP_PKGS = setOf(
        // Meetings and workplace chat.
        "com.google.android.apps.tachyon", // Google Meet
        "us.zoom.videomeetings", // Zoom Workplace
        "com.Slack", // Slack (case-sensitive)
        "com.microsoft.teams", // Microsoft Teams
        "com.cisco.wx2.android", // Webex
        "com.google.android.apps.dynamite", // Google Chat
        "com.mattermost.rn", // Mattermost
        "chat.rocket.android", // Rocket.Chat
        "com.zoho.chat", // Zoho Cliq

        // Documents, notes and collaboration.
        "com.google.android.apps.docs.editors.docs", // Google Docs
        "com.google.android.apps.docs.editors.sheets", // Google Sheets
        "com.google.android.apps.docs.editors.slides", // Google Slides
        "com.google.android.apps.docs", // Google Drive
        "com.microsoft.office.word", // Microsoft Word
        "com.microsoft.office.excel", // Microsoft Excel
        "com.microsoft.office.powerpoint", // Microsoft PowerPoint
        "com.microsoft.office.onenote", // Microsoft OneNote
        "com.microsoft.skydrive", // Microsoft OneDrive
        "com.dropbox.android", // Dropbox
        "notion.id", // Notion
        "com.evernote", // Evernote
        "md.obsidian", // Obsidian
        "com.google.android.keep", // Google Keep
        "com.atlassian.android.confluence.core", // Confluence Cloud

        // Tasks, calendars and project management.
        "com.asana.app", // Asana
        "com.trello", // Trello
        "com.monday.monday", // monday.com
        "co.mangotechnologies.clickup", // ClickUp
        "com.atlassian.android.jira.core", // Jira Cloud
        "com.todoist", // Todoist
        "com.ticktick.task", // TickTick
        "com.microsoft.todos", // Microsoft To Do
        "com.google.android.apps.tasks", // Google Tasks
        "com.basecamp.bc3", // Basecamp
        "com.smartsheet.android", // Smartsheet
        "com.wrike", // Wrike
        "com.formagrid.airtable", // Airtable
        "com.google.android.calendar", // Google Calendar

        // Brazilian HR, time tracking and employee benefits.
        "com.totvs.hr.mobile", // Meu RH (TOTVS)
        "br.com.senior.employee", // Waapi - HCM Senior
        "com.tangerino.app", // Sólides / Tangerino
        "br.com.pontomais.v2", // Pontomais
        "br.com.ahgora.ahgoramulti", // Meu Registro de Ponto / Ahgora Multi
        "ws.hanzo.Vrrh", // SuperApp VR / VR e Você
        "br.com.flashapp", // Flash Benefícios e Despesas
        "air.br.com.alelo.mobile.android", // Meu Alelo
        "br.com.mobile.ticket", // Ticket
        "com.primety.sodexomobile", // Pluxee Brasil / Sodexo
    )

    val AUTH_APP_PKGS = setOf(
        // Authenticators.
        "com.google.android.apps.authenticator2", // Google Authenticator
        "com.azure.authenticator", // Microsoft Authenticator
        "com.authy.authy", // Twilio Authy
        "com.duosecurity.duomobile", // Duo Mobile
        "com.okta.android.auth", // Okta Verify
        "com.beemdevelopment.aegis", // Aegis
        "io.ente.auth", // Ente Auth
        "com.twofasapp", // 2FAS Authenticator
        "org.fedorahosted.freeotp", // FreeOTP
        "com.yubico.yubioath", // Yubico Authenticator
        "com.bitwarden.authenticator", // Bitwarden Authenticator
        "com.rsa.securidapp", // RSA Authenticator

        // Password and passkey managers.
        "com.x8bit.bitwarden", // Bitwarden Password Manager
        "com.onepassword.android", // 1Password
        "com.dashlane", // Dashlane
        "com.lastpass.lpandroid", // LastPass
        "com.kunzisoft.keepass.free", // KeePassDX (Google Play)
        "com.kunzisoft.keepass.libre", // KeePassDX (F-Droid)
        "keepass2android.keepass2android", // Keepass2Android
        "keepass2android.keepass2android_nonet", // Keepass2Android Offline
        "proton.android.pass", // Proton Pass
        "com.nordpass.android.app.password.manager", // NordPass
        "com.callpod.android_apps.keeper", // Keeper
        "io.enpass.app", // Enpass

        // Digital identity and signing.
        "com.bankid.bus", // BankID (Sweden)
        "dk.mitid.app.android", // MitID
        "be.bmid.itsme", // itsme
        "com.verisec.mobile.frejaeid", // Freja

        // Certificates and signatures commonly used in Brazil.
        "br.com.valid.vidaas", // VIDaaS (VALID)
        "br.com.vaultid.apps.authenticator", // Bird ID (Soluti)
        "br.com.certisign.remoteid", // remoteID Certisign
        "com.docusign.ink", // Docusign
    )

    val GOV_APP_PKGS = setOf(
        // Brazil: national identity and document verification.
        "br.gov.meugovbr", // gov.br / digital CIN
        "br.gov.serpro.cnhe", // CNH do Brasil / Carteira Digital de Trânsito
        "com.identidadenacional", // Carteira Identidade Nacional (QR verifier)
        "br.com.valid.rnm", // Carteira Digital do Migrante (Polícia Federal)
        "br.gov.serpro.lince", // Vio: QR Seguro (SERPRO)

        // Brazil: work, benefits, education and public health.
        "br.gov.dataprev.meuinss", // Meu INSS
        "br.gov.dataprev.carteiradigital", // Carteira de Trabalho Digital
        "br.gov.dataprev.meucadunico", // Cadastro Único
        "br.gov.caixa.fgts.trabalhador", // FGTS
        "br.gov.caixa.bolsafamilia", // Bolsa Família / Auxílio Brasil
        "br.gov.caixa.trabalhador", // Benefícios Sociais CAIXA / CAIXA Trabalhador
        "br.gov.mds.meusocial", // Meu Social - Gás do Povo
        "com.idjovem2", // ID Jovem
        "br.gov.mec.jornada.estudante", // Jornada do Estudante / Pé-de-Meia
        "br.gov.caixa.fies", // FIES
        "br.gov.datasus.cnsdigital", // Meu SUS Digital / Conecte SUS

        // Brazil: federal taxes and service invoices.
        "br.gov.economia.receita.rfb", // Receita Federal
        "br.gov.fazenda.receita.irpf", // Meu Imposto de Renda (legacy)
        "br.gov.fazenda.receita.mei", // MEI
        "br.gov.fazenda.receita.eprocesso", // e-Processo
        "eSocial.Android", // eSocial Doméstico (case-sensitive)
        "br.gov.nfsemobiletomador", // NFSe Cidadão
        "br.gov.nfsemobileemissor", // NFSe Mobile

        // Brazil: elections and civic participation.
        "br.jus.tse.eleitoral.etitulo", // e-Título
        "br.jus.tse.resultados", // Resultados
        "br.jus.trees.pardalmobile", // Pardal
        "br.jus.tse.BoletimNaMao", // Boletim na Mão (case-sensitive)
        "br.jus.tse.eleitoral.mesarios", // Mesário

        // Brazil: safety, consumer rights and public services.
        "com.celularlegal", // Celular Seguro BR
        "br.gov.sinesp.cidadao.android", // Sinesp Cidadão
        "br.com.consumidor", // Consumidor.gov.br
        "br.com.anatel.consumidor", // Anatel Consumidor
        "br.gov.aneel.ouvidoria", // ANEEL Consumidor
        "br.gov.mmfdh.guiadireitoseservicos", // Clique Cidadania
        "br.gov.sisdpu", // DPU Cidadão
        "br.gov.serpro.pgfn.devedores", // Dívida Aberta
        "br.com.correios.preatendimento", // Correios

        // Brazil: state identity documents and appointments.
        "br.com.vidaas.sp", // RG Digital São Paulo
        "br.com.valid.rgmg", // RG Digital Minas Gerais
        "br.gov.rj.proderj.identidadedigital", // Identidade Digital RJ
        "br.com.vidaas.go", // RG Nacional GO
        "br.com.valid.rgpi", // ID Piauí
        "br.gov.ma.ssp.rgdigital", // ID Maranhão / RG Digital MA
        "br.com.vsoft.certfy.PSAL.MobileRGDigital", // RG Digital AL
        "br.com.vsoft.certfy.PSRN.MobileRGDigital", // RG Digital RN
        "br.com.valid.cinpcdf", // CIN PCDF
        "com.procergs.identidadefacilrs", // Identidade Fácil RS

        // Brazil: state citizen-service portals.
        "br.gov.sp.prodesp.pptdigital", // Poupatempo SP.GOV.BR
        "br.gov.prodemge.projetosocialminas", // MG App - Cidadão
        "br.gov.rj.proderj.rjdigital", // RJ Digital
        "br.gov.ba.sacdigital", // ba.gov.br / SAC Digital
        "br.gov.ce.cearaapp", // Ceará Digital / Ceará App
        "br.gov.es.esgov", // ES.GOV
        "br.gov.es.prodest.espm", // ES na Palma da Mão (legacy)
        "br.gov.sc.scfacil.twa", // SC Fácil
        "br.go.gov.br.goiasdigital", // Expresso Goiás
        "br.gov.pi.pidigital", // Gov.pi Cidadão
        "br.gov.mt.cepromat.mtcidadao", // MT Cidadão
        "br.gov.ms.msapp", // MS Digital
        "br.gov.df.eGDF", // eGDF (case-sensitive)
        "br.gov.ap.apdigital", // AP Digital
        "br.gov.ro.rondonia.cidadao", // Portal do Cidadão (Rondônia)

        // Brazil: official state driver and vehicle services.
        "br.gov.sp.detran.consultas", // Detran-SP
        "br.gov.rj.proderj.postodigitaldetran", // DETRAN RJ Digital
        "com.celepar.artech.detranpr", // Detran/PR InteliGENTE
        "br.gov.pr.celepar.detran.primeirahabilitacao", // Detran/PR 1ª Habilitação
        "br.com.mesotec.detrandf", // DETRAN-DF
        "br.gov.ce.detran.mobile", // Meu Detran CE
        "br.gov.sc.detran.servicos.app", // Detran SC
        "app.detran.go.gov.br.detran", // Detran GO ON
        "br.gov.pe.detran.mobileapp.detran_pe.prod", // DETRAN-PE
        "br.gov.ap.detranap.portalapp", // DETRAN AP
        "br.gov.ro.detran.centralcidadao", // Central Serviços - DETRAN-RO
        "com.detranmobile", // Detran-SE
        "br.gov.ms.detran.meudetranms", // Meu Detran MS

        // Brazil: state taxpayer services and receipt programs.
        "br.gov.sp.fazenda.nfp.app", // Nota Fiscal Paulista
        "br.gov.pr.celepar.sefa.nfparana", // Nota Paraná
        "br.gov.rs.procergs.nfg", // Nota Fiscal Gaúcha
        "com.app.notamineira", // Nota Fiscal Mineira
        "br.gov.ce.sefaz.suanotatemvalor.app", // Sua Nota Tem Valor (Ceará)
        "br.gov.rn.set.notafiscalpotiguar.app", // Nota Potiguar
        "br.gov.df.fazenda.sefacil", // Economia DF
        "br.gov.df.contalegal.app", // Conta Legal (Distrito Federal)

        // Brazil: major municipal citizen-service portals.
        "com.pmsp.sp156", // SP156 (São Paulo)
        "br.gov.pe.recife.conecta", // Conecta Recife
        "br.org.curitiba.ici.curitiba156", // Curitiba 156

        // Other countries: official government services and digital identity.
        "id.gov.pt", // Portugal: gov.pt / id.gov.pt
        "ar.gob.argentinagobar", // Argentina: Mi Argentina
        "sg.ndi.sp", // Singapore: Singpass
        "fr.gouv.franceidentite", // France: France Identité
        "com.digilocker.android", // India: DigiLocker
        "in.gov.umang.negd.g2c", // India: UMANG
        "uk.gov.onelogin", // United Kingdom: GOV.UK One Login
        "pl.nask.mobywatel", // Poland: mObywatel
        "it.ipzs.cieid", // Italy: CieID
        "it.pagopa.io.app", // Italy: IO
        "ua.gov.diia.app", // Ukraine: Diia
        "tr.gov.turkiye.edevlet.kapisi", // Türkiye: e-Devlet Kapısı
        "ae.uaepass.mainapp", // United Arab Emirates: UAE PASS
        "au.gov.mygov.mygovapp", // Australia: myGov
        "nl.rijksoverheid.digid.pub", // Netherlands: DigiD
    )

    val EREADER_APP_PKGS = setOf(
        // Bookstores and library borrowing.
        "com.amazon.kindle", // Amazon Kindle
        "com.google.android.apps.books", // Google Play Books
        "com.kobobooks.android", // Kobo Books
        "bn.ereader", // Barnes & Noble NOOK
        "com.overdrive.mobile.android.libby", // Libby

        // Dedicated ebook readers, including paid builds.
        "com.flyersoft.moonreader", // Moon+ Reader
        "com.flyersoft.moonreaderp", // Moon+ Reader Pro
        "org.readera", // ReadEra
        "org.readera.premium", // ReadEra Premium
        "org.geometerplus.zlibrary.ui.android", // FBReader
        "org.geometerplus.fbreader", // FBReader Premium
        "com.obreey.reader", // PocketBook Reader
    )

    val MUSIC_APP_PKGS = setOf(
        // Music streaming and playback.
        "com.spotify.music", // Spotify
        "com.google.android.apps.youtube.music", // YouTube Music
        "com.apple.android.music", // Apple Music
        "com.amazon.mp3", // Amazon Music
        "deezer.android.app", // Deezer
        "com.aspiro.tidal", // TIDAL
        "com.soundcloud.android", // SoundCloud
        "com.pandora.android", // Pandora
        "com.sec.android.app.music", // Samsung Music
        "com.maxmpz.audioplayer", // Poweramp
        "in.krosbits.musicolet", // Musicolet

        // Sheet music, chords, and tabs.
        "com.musescore.playerlite", // MuseScore
        "com.studiosol.cifraclub", // Cifra Club
        "com.ultimateguitar.tabs", // Ultimate Guitar: Chords & Tabs
        "com.ultimateguitar.ugpro", // Ultimate Guitar: Tabs & Chords (Australia)
        "com.songsterr", // Songsterr
        "net.chordify.chordify", // Chordify
        "com.musicnotes.xamarin.android.smv", // Musicnotes
        "com.zubersoft.mobilesheetspro", // MobileSheets
        "com.zubersoft.mobilesheetsfree", // MobileSheets Trial
        "com.arobasmusic.guitarpro", // Guitar Pro
    )

    // Combined once; hash-backed membership checks are O(1) on average.
    val IDLE_APP_PACKAGES =
        MAP_APP_PKGS + FINANCE_APP_PKGS + TRANSPORT_APP_PKGS +
            UTILITY_APP_PKGS + WORK_APP_PKGS + AUTH_APP_PKGS + GOV_APP_PKGS +
            EREADER_APP_PKGS + MUSIC_APP_PKGS
}
