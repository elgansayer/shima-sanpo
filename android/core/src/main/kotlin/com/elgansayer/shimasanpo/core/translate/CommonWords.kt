package com.elgansayer.shimasanpo.core.translate

/**
 * Words that the course's lines use and its vocabulary list leaves out: endings, compound particles,
 * suffixes and some everyday words, written for this app. Each line is the word, its reading when it
 * has kanji, and its meaning.
 */
internal object CommonWords {
    val entries: List<GlossEntry> by lazy {
        TEXT.trim().lines().map { line ->
            val part = line.trim().split("|")
            if (part.size == 3) GlossEntry(part[0], part[1], part[2]) else GlossEntry(part[0], part[0], part[1])
        }
    }

    private const val TEXT = """
な|joins an adjective to a noun; don’t (at the end)
じゃ|then; isn’t (with ない)
まま|as it is, unchanged
はず|should be, expected to be
みたい|like, seems
にくい|hard to (do)
やすい|easy to (do)
つつ|while; although
ながら|while; although
たり|doing things such as
だり|doing things such as
どころか|far from; let alone
どころ|not the time for
とともに|together with; as
につれて|as (one thing changes, another does)
にしたがって|as; in accordance with
に従って|にしたがって|as; in accordance with
によって|by; depending on
による|due to; according to
にとって|for, to (someone)
において|in, at (formal)
における|in, at (formal)
にて|in, at (formal)
にわたって|over, throughout
にかけて|until, through (a period)
につけ|whenever
につき|per; because of
に関する|にかんする|about, concerning
に関して|にかんして|about, concerning
に対して|にたいして|towards, against; in contrast to
に対する|にたいする|towards, against
に当たって|にあたって|at the time of
に際して|にさいして|on the occasion of
を通じて|をつうじて|through; throughout
を通して|をとおして|through; throughout
をめぐって|over, concerning
からには|now that, since
ともかく|setting aside; anyway
さておき|setting aside
あげく|in the end, after all that
もとより|of course, not to mention
かけ|half done, in the middle of
がち|tends to
気味|ぎみ|a little, a touch of
ごと|every, each
ずつ|each, at a time
とたん|the moment that
ものの|although
わり|relatively, considering
すら|even
って|says (quoting); as for
どおり|as, according to
ちゃ|if, must not (casual)
ちゃう|ends up doing (casual)
てる|is doing (casual)
てた|was doing (casual)
らしい|seems, apparently
っぱなし|leaving as it is
っけ|was it? (trying to remember)
べき|should
のみ|only
なんて|such as; how…!
なあ|(a wish or a feeling)
など|and so on
たち|(makes a group of people)
ころ|around (a time); when
ごろ|around (a time)
頃|ころ|around (a time); when
せい|because of, the fault of
そのもの|itself
ほかならない|nothing but
たまらない|unbearably, so much
かねない|might well (something bad)
かねる|cannot (polite)
いけない|must not; no good
いけません|must not; not allowed
しれない|might (after かも)
しれません|might (after かも)
られない|cannot; is not (done)
られる|can; is (done)
いただける|can receive (polite); could you please
ござる|there is, is (very polite)
もらえる|can get; could you
それなら|in that case
それで|and so
そこで|so, therefore; there
こうして|in this way
これから|from now on
だからといって|even so
できるだけ|as much as possible
まずは|first of all
けれど|but, although
ごめん|sorry
もうすぐ|soon
もと|basis; under (someone’s guidance)
ついで|while at it, on the way
こんな|this kind of
もう一度|もういちど|once more
一度|いちど|once
次に|つぎに|next
何と|なんと|what, how
何とか|なんとか|somehow
本当に|ほんとうに|really
意外と|いがいと|surprisingly
危うく|あやうく|nearly, almost
当然|とうぜん|naturally
大きな|おおきな|big
小さな|ちいさな|small
会|かい|meeting, party, club
書|しょ|document, writing
方|かた|way of doing; person (polite); side
度|ど|time (how often); degree
者|しゃ|person
状|じょう|condition; letter
費|ひ|cost, expenses
化|か|becoming, turning into
件|けん|matter, case
祭|さい|festival
展|てん|exhibition
届|とどけ|notice, form
部|ぶ|department; part; copy
語|ご|word, language
場|ば|place, occasion
室|しつ|room
様|さま|Mr, Ms (very polite)
員|いん|member, staff
用|よう|for the use of; business
役|やく|role; use
名|めい|name; number of people
枚|まい|(counts flat things)
冊|さつ|(counts books)
回|かい|times, occasions
社|しゃ|company
機|き|machine; chance
局|きょく|office, bureau
品|しな|goods, item
院|いん|institution, hospital
課|か|section; lesson
割|わり|ten per cent; rate
職|しょく|job, post
週|しゅう|week
分|ぶん|part, share; minute
末|まつ|the end
順|じゅん|order
元|もと|origin; former
古|こ|old
最|さい|most
増|ぞう|increase
管|かん|pipe
図|ず|diagram
傷|きず|wound, scratch
城|しろ|castle
筆|ふで|brush
身|み|body; oneself
筋|すじ|plot, logic; muscle
折|おり|occasion
量|りょう|amount
際|さい|when, on the occasion of
先|さき|ahead, the future; destination
気|き|mind, feeling, attention
念|ねん|care; thought
奥|おく|the back, the depths
街|まち|town, streets
客|きゃく|guest, customer
劇|げき|play, drama
次第|しだい|as soon as; depending on
限り|かぎり|as long as; limit
抜き|ぬき|without, leaving out
早め|はやめ|a little early
多く|おおく|many, much
遅れ|おくれ|delay
作り|つくり|making
付け|つけ|attaching; dated
支え|ささえ|support
飾り|かざり|decoration
空き|あき|vacancy, free space
帰り|かえり|the way home
動き|うごき|movement
残り|のこり|the rest
争い|あらそい|dispute
集まり|あつまり|gathering
起こり|おこり|origin
当たり|あたり|per; a hit
お送り|おおくり|sending (polite)
お願い|おねがい|request, favour
お尋ね|おたずね|asking (polite)
お隣|おとなり|next door
ご覧|ごらん|looking (polite)
拝見|はいけん|looking at (humble)
時半|じはん|half past
十人|じゅうにん|ten people
その後|そのご|after that
先ほど|さきほど|a little while ago
前回|ぜんかい|last time
前年|ぜんねん|the year before
来年度|らいねんど|next financial year
従来|じゅうらい|until now, usual
最中|さいちゅう|in the middle of
夜間|やかん|at night
最新|さいしん|latest, newest
最大|さいだい|largest, maximum
新規|しんき|new
通常|つうじょう|usual
無事|ぶじ|safely, without trouble
不要|ふよう|not needed
不足|ふそく|shortage
不良|ふりょう|poor, faulty
有無|うむ|whether there is or not
欠かせない|かかせない|essential
思えない|おもえない|cannot believe, does not seem
満たない|みたない|less than
問わず|とわず|regardless of
見やすい|みやすい|easy to see
やり方|やりかた|way of doing
書き方|かきかた|how to write
選び方|えらびかた|how to choose
整備|せいび|upkeep, improvement
統合|とうごう|merger
人物|じんぶつ|person, character
清掃|せいそう|cleaning
公開|こうかい|opening to the public
試食|ししょく|tasting
講習|こうしゅう|course, training
給食|きゅうしょく|school lunch
給水|きゅうすい|water supply
防災|ぼうさい|disaster preparedness
防音|ぼうおん|soundproofing
申込|もうしこみ|application
菓子|かし|sweets, cakes
改修|かいしゅう|repair, renovation
改築|かいちく|rebuilding
修復|しゅうふく|restoration
木工|もっこう|woodwork
体験|たいけん|experience, trial
園芸|えんげい|gardening
決算|けっさん|closing the accounts
決議|けつぎ|resolution
民家|みんか|private house
空き家|あきや|empty house
誘致|ゆうち|attracting (business)
短編|たんぺん|short story, short film
長編|ちょうへん|full-length work
続編|ぞくへん|sequel
再編|さいへん|reorganisation
新設|しんせつ|newly set up
洋裁|ようさい|dressmaking
調整|ちょうせい|adjustment
初心者|しょしんしゃ|beginner
当事者|とうじしゃ|the people concerned
待ち時間|まちじかん|waiting time
恋愛|れんあい|romance
優先|ゆうせん|priority
仕入れ|しいれ|buying in stock
先行|せんこう|going ahead, advance
予測|よそく|prediction
活躍|かつやく|doing well
活用|かつよう|making good use
青春|せいしゅん|youth
算出|さんしゅつ|calculation
複写|ふくしゃ|copy
看板|かんばん|sign, signboard
経路|けいろ|route
実話|じつわ|true story
電子|でんし|electronic
一覧|いちらん|list
長続き|ながつづき|lasting long
否定|ひてい|denial
表示|ひょうじ|display, label
提示|ていじ|showing, presenting
出来事|できごと|event, happening
白紙|はくし|blank page; a fresh start
確保|かくほ|securing
舞台劇|ぶたいげき|stage play
自宅|じたく|one’s own home
実家|じっか|parents’ home
送付|そうふ|sending
注目|ちゅうもく|attention
講堂|こうどう|hall
小包|こづつみ|parcel
追加|ついか|addition
服装|ふくそう|clothes, dress
衣装|いしょう|costume
縮尺|しゅくしゃく|scale (of a map)
高層|こうそう|high-rise
曲目|きょくもく|piece, programme
正座|せいざ|kneeling upright
伝票|でんぴょう|slip, voucher
台数|だいすう|number of machines
部数|ぶすう|number of copies
個数|こすう|number of items
品数|しなかず|number of items
便数|びんすう|number of services
水道局|すいどうきょく|water board
野鳥|やちょう|wild bird
警察官|けいさつかん|police officer
体操|たいそう|gymnastics, exercises
司書|ししょ|librarian
栄養士|えいようし|dietitian
独り言|ひとりごと|talking to oneself
緑地|りょくち|green space
出店|しゅってん|opening a stall
学芸|がくげい|arts and sciences
漁協|ぎょきょう|fishing cooperative
農協|のうきょう|farming cooperative
商工会|しょうこうかい|chamber of commerce
所有|しょゆう|ownership
転倒|てんとう|falling over
浸水|しんすい|flooding
損傷|そんしょう|damage
混乱|こんらん|confusion
路面|ろめん|road surface
道幅|みちはば|width of a road
道のり|みちのり|distance, way
日照|にっしょう|sunshine
海面|かいめん|surface of the sea
手作業|てさぎょう|work by hand
手入れ|ていれ|care, upkeep
手すり|てすり|handrail
手元|てもと|at hand
入港|にゅうこう|coming into port
出航|しゅっこう|setting sail
岸壁|がんぺき|quay
待機|たいき|standing by
利点|りてん|advantage
参入|さんにゅう|entering (a market)
別室|べっしつ|separate room
室内|しつない|indoors
町内|ちょうない|the neighbourhood
一文|いちぶん|one sentence
有線|ゆうせん|wired
小屋|こや|hut
訪問|ほうもん|visit
主役|しゅやく|leading role
宛名|あてな|addressee
仮住まい|かりずまい|temporary home
教員|きょういん|teacher
設置|せっち|installing
資材|しざい|materials
業者|ぎょうしゃ|contractor, trader
用地|ようち|site, land
工具|こうぐ|tool
工期|こうき|building period
研究所|けんきゅうじょ|research institute
法務|ほうむ|legal affairs
運送|うんそう|transport
土砂降り|どしゃぶり|downpour
店主|てんしゅ|shop owner
取り違え|とりちがえ|mix-up
仕立て屋|したてや|tailor
水はけ|みずはけ|drainage
人員|じんいん|staff numbers
配置|はいち|layout
正義|せいぎ|justice
両立|りょうりつ|doing both
首都|しゅと|capital city
鼻歌|はなうた|humming
告白|こくはく|confession
反映|はんえい|reflection
交代|こうたい|taking turns
古本屋|ふるほんや|second-hand bookshop
西口|にしぐち|west exit
東口|ひがしぐち|east exit
鳴る|なる|to ring, to sound
踏まえる|ふまえる|to take into account
応える|こたえる|to respond to
気づく|きづく|to notice
募る|つのる|to recruit; to grow stronger
練り直す|ねりなおす|to rework
作り直す|つくりなおす|to make again
込める|こめる|to put into
目立つ|めだつ|to stand out
触れる|ふれる|to touch; to mention
引き上げる|ひきあげる|to raise
知らす|しらす|to inform
聞かす|きかす|to tell
考え抜く|かんがえぬく|to think through
読み切る|よみきる|to read to the end
使い切る|つかいきる|to use up
反す|はんす|to go against
達す|たっす|to reach
先立つ|さきだつ|to come before
抱え込む|かかえこむ|to take on too much
降り出す|ふりだす|to start to fall
計る|はかる|to measure
測る|はかる|to measure
張る|はる|to stretch, to put up
書き込む|かきこむ|to write in
解く|とく|to solve, to untie
解ける|とける|to melt; to be solved
取れる|とれる|can take; to come off
上る|のぼる|to go up
呼び止める|よびとめる|to call out to stop someone
駆け寄る|かけよる|to run up to
付ける|つける|to attach, to put on
付く|つく|to be attached, to come with
来たす|きたす|to cause
緩む|ゆるむ|to loosen
分かれる|わかれる|to split, to divide
こだわる|to be particular about
よこす|to send over
かさむ|to mount up
そろう|to be complete, to gather
やってくる|to come along
アニメ|cartoon, anime
アラーム|alarm
アレルギー|allergy
スリップ|slipping
テント|tent
ドラマ|drama, TV series
フランス|France
フランス語|フランスご|French
ベル|bell
ベンチ|bench
ミュージカル|musical
メモ|note
ヨガ|yoga
レモン|lemon
田中|たなか|Tanaka (family name)
山田|やまだ|Yamada (family name)
木村|きむら|Kimura (family name)
石田|いしだ|Ishida (family name)
横浜|よこはま|Yokohama (city)
ケン|Ken (name)
ミナ|Mina (name)
"""
}
