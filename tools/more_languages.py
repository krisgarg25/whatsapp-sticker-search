"""
The website in Turkish, Urdu, French, German and Italian (1 January 2027, with version 0.9, whose app speaks them):
the words around each page, and a page of sound stickers to hear and download in each. The ten animals are the
app's own funny-<language> packs (tools/app_memes.py). Laid out by tools/build_site.py.
"""
MONTHS = {"tr": ["Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"],
          "ur": ["جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون", "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر"],
          "fr": ["janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"],
          "de": ["Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"],
          "it": ["gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"]}
LANG_EN = {"tr": "Turkish", "ur": "Urdu", "fr": "French", "de": "German", "it": "Italian"}
LANG_NAMES = {"tr": "Türkçe", "ur": "اردو", "fr": "Français", "de": "Deutsch", "it": "Italiano"}
SWITCH = {"tr": "Bu sayfa Türkçe", "ur": "یہ صفحہ اردو میں", "fr": "Cette page en français", "de": "Diese Seite auf Deutsch", "it": "Questa pagina in italiano"}
WORD = {"tr": "çıkartma", "ur": "اسٹیکر", "fr": "sticker", "de": "Sticker", "it": "sticker"}

_KRIS, _REPO = '<a href="https://github.com/krisgarg25">Kris Garg</a>', "https://github.com/krisgarg25/whatsapp-sticker-search"
CHROME = {
    "tr": {"locale": "tr_TR", "skip": "İçeriğe geç", "star_label": "Sticker Search'e GitHub'da yıldız ver", "star": "Yıldız", "download": "İndir",
           "blurb": "Android için ücretsiz ve açık kaynaklı WhatsApp çıkartma arama ve sesli çıkartma yapma uygulaması. Her şey telefonunda çalışır.",
           "star_line": f'İşine yaradıysa <a href="{_REPO}">GitHub\'da yıldız ver</a>: başkaları böyle buluyor.',
           "fine": f"Sticker Search, {_KRIS} tarafından geliştirilen bağımsız bir uygulamadır. WhatsApp veya Meta ile bağlantılı değildir; onlar tarafından desteklenmez ya da onaylanmaz. WhatsApp, sahibinin ticari markasıdır. Kod MIT lisanslıdır.",
           "by": "Yazan:", "maker": "Sticker Search'ün geliştiricisi", "updated": "Güncelleme:", "get_app": "Uygulamayı indir", "keep_reading": "Bunlar da var",
           "close_title": "İlk sesli çıkartmanı yap", "close_text": "Sticker Search ücretsiz, açık kaynaklı ve Android 10 veya üstünde çalışır. Uygulama Türkçe.",
           "play": "Google Play'den indir", "star_btn": "GitHub'da yıldız", "close_note": "Beğendin mi? Google Play'de bir puan ya da GitHub'da bir yıldız, başkalarının bulmasına yardım eder. <a href=\"{BASE}download/\">Kurulum yardımı (İngilizce)</a>", "home": "Ana sayfa"},
    "ur": {"locale": "ur_PK", "skip": "مواد پر جائیں", "star_label": "GitHub پر Sticker Search کو اسٹار دیں", "star": "اسٹار", "download": "ڈاؤن لوڈ",
           "blurb": "Android کے لیے مفت اور اوپن سورس WhatsApp اسٹیکر سرچ اور آواز والے اسٹیکر بنانے کی ایپ۔ سب کچھ آپ کے فون پر چلتا ہے۔",
           "star_line": f'کام آئی ہو تو <a href="{_REPO}">GitHub پر اسٹار دیں</a>: اسی سے دوسروں کو ملتی ہے۔',
           "fine": f"Sticker Search ایک آزاد ایپ ہے جو {_KRIS} نے بنائی ہے۔ اس کا WhatsApp یا Meta سے کوئی تعلق نہیں، نہ ہی ان کی سرپرستی یا منظوری ہے۔ WhatsApp اپنے مالک کا ٹریڈ مارک ہے۔ کوڈ MIT لائسنس کے تحت ہے۔",
           "by": "تحریر:", "maker": "Sticker Search کے بنانے والے", "updated": "اپ ڈیٹ:", "get_app": "ایپ حاصل کریں", "keep_reading": "یہ بھی دیکھیں",
           "close_title": "اپنا پہلا آواز والا اسٹیکر بنائیں", "close_text": "Sticker Search مفت اور اوپن سورس ہے اور Android 10 یا نئے فون پر چلتی ہے۔ ایپ اردو میں ہے۔",
           "play": "Google Play سے حاصل کریں", "star_btn": "GitHub پر اسٹار", "close_note": "پسند آئی؟ Google Play پر ریٹنگ یا GitHub پر اسٹار سے دوسروں کو ڈھونڈنے میں مدد ملتی ہے۔ <a href=\"{BASE}download/\">انسٹال کرنے میں مدد (انگریزی)</a>", "home": "ہوم"},
    "fr": {"locale": "fr_FR", "skip": "Aller au contenu", "star_label": "Mettre une étoile à Sticker Search sur GitHub", "star": "Étoile", "download": "Télécharger",
           "blurb": "Recherche de stickers WhatsApp et création de stickers sonores pour Android, gratuit et open source. Tout se passe sur votre téléphone.",
           "star_line": f'Utile ? <a href="{_REPO}">Mettez une étoile sur GitHub</a> : c’est ainsi que d’autres la trouvent.',
           "fine": f"Sticker Search est une app indépendante de {_KRIS}. Elle n’est ni affiliée à WhatsApp ou Meta, ni sponsorisée ou approuvée par eux. WhatsApp est une marque de son propriétaire. Code sous licence MIT.",
           "by": "Par", "maker": "créateur de Sticker Search", "updated": "Mis à jour le", "get_app": "Obtenir l’app", "keep_reading": "À voir aussi",
           "close_title": "Créez votre premier sticker sonore", "close_text": "Sticker Search est gratuit, open source et fonctionne sur Android 10 ou plus récent. L’app est en français.",
           "play": "Disponible sur Google Play", "star_btn": "Étoile sur GitHub", "close_note": "Ça vous plaît ? Une note sur Google Play ou une étoile sur GitHub aide les autres à la trouver. <a href=\"{BASE}download/\">Aide à l’installation (en anglais)</a>", "home": "Accueil"},
    "de": {"locale": "de_DE", "skip": "Zum Inhalt", "star_label": "Sticker Search auf GitHub einen Stern geben", "star": "Stern", "download": "Herunterladen",
           "blurb": "Kostenlose, quelloffene App für Android: WhatsApp-Sticker suchen und Sticker mit Ton machen. Alles läuft auf deinem Handy.",
           "star_line": f'Hilft sie dir? <a href="{_REPO}">Gib ihr einen Stern auf GitHub</a>, so finden andere sie.',
           "fine": f"Sticker Search ist eine unabhängige App von {_KRIS}. Sie ist weder mit WhatsApp oder Meta verbunden noch von ihnen gesponsert oder empfohlen. WhatsApp ist eine Marke des jeweiligen Inhabers. Code unter MIT-Lizenz.",
           "by": "Von", "maker": "Macher von Sticker Search", "updated": "Aktualisiert am", "get_app": "App holen", "keep_reading": "Auch hier",
           "close_title": "Mach deinen ersten Sticker mit Ton", "close_text": "Sticker Search ist kostenlos, quelloffen und läuft ab Android 10. Die App ist auf Deutsch.",
           "play": "Bei Google Play laden", "star_btn": "Stern auf GitHub", "close_note": "Gefällt sie dir? Eine Bewertung bei Google Play oder ein Stern auf GitHub hilft anderen, sie zu finden. <a href=\"{BASE}download/\">Hilfe beim Installieren (Englisch)</a>", "home": "Startseite"},
    "it": {"locale": "it_IT", "skip": "Vai al contenuto", "star_label": "Dai una stella a Sticker Search su GitHub", "star": "Stella", "download": "Scarica",
           "blurb": "App gratuita e open source per Android: cerca gli sticker di WhatsApp e crea sticker con l’audio. Tutto funziona sul tuo telefono.",
           "star_line": f'Ti è utile? <a href="{_REPO}">Dalle una stella su GitHub</a>: è così che altri la trovano.',
           "fine": f"Sticker Search è un’app indipendente di {_KRIS}. Non è affiliata a WhatsApp o Meta, né sponsorizzata o approvata da loro. WhatsApp è un marchio del rispettivo proprietario. Codice con licenza MIT.",
           "by": "Di", "maker": "creatore di Sticker Search", "updated": "Aggiornato il", "get_app": "Scarica l’app", "keep_reading": "Guarda anche",
           "close_title": "Crea il tuo primo sticker con audio", "close_text": "Sticker Search è gratis, open source e funziona da Android 10 in su. L’app è in italiano.",
           "play": "Scarica da Google Play", "star_btn": "Stella su GitHub", "close_note": "Ti piace? Un voto su Google Play o una stella su GitHub aiuta gli altri a trovarla. <a href=\"{BASE}download/\">Aiuto per l’installazione (in inglese)</a>", "home": "Home"},
}

STRIP = {
    "tr": ("O çıkartmayı bulamıyor musun?", "Üzerinde ne yazdığını ya da ne göründüğünü yaz, ya da bir yüze dokun. Sticker Search sana gelen bütün çıkartmaların arasından bulur; hepsi telefonunda, hiçbir şey yüklenmez. Android için ücretsiz, Türkçe."),
    "ur": ("وہ اسٹیکر نہیں مل رہا؟", "لکھیں کہ اس میں کیا نظر آتا ہے، یا کسی چہرے پر ٹیپ کریں۔ Sticker Search اسے آپ کے سب اسٹیکرز میں سے ڈھونڈ دیتی ہے، فون پر ہی، کچھ اپ لوڈ نہیں ہوتا۔ Android کے لیے مفت، اردو میں۔"),
    "fr": ("Ce sticker est introuvable ?", "Tapez ce qui est écrit dessus ou ce qu’il montre, ou touchez un visage. Sticker Search le retrouve parmi tous ceux que vous avez reçus, sur votre téléphone, sans rien envoyer. Gratuit pour Android, en français."),
    "de": ("Findest du den einen Sticker nicht?", "Schreib, was draufsteht oder was er zeigt, oder tippe auf ein Gesicht. Sticker Search findet ihn unter allen, die du je bekommen hast, direkt auf dem Handy, ohne etwas hochzuladen. Kostenlos für Android, auf Deutsch."),
    "it": ("Non trovi quello sticker?", "Scrivi cosa c’è scritto o cosa mostra, oppure tocca un volto. Sticker Search lo trova tra tutti quelli che hai ricevuto, sul telefono, senza caricare nulla. Gratis per Android, in italiano."),
}

SEND = {
    "tr": {"send": "Gönder", "save": "Kaydet", "failed": "Olmadı. Bunun yerine Kaydet'i kullan.", "how": "Bu çıkartmalar WhatsApp'ta nasıl gönderilir?",
           "android": "Android'de", "android_steps": ["Bir çıkartmanın altındaki <strong>Gönder</strong>'e dokun.", "Paylaşım menüsünde <strong>WhatsApp</strong>'ı, sonra sohbeti seç.", "Fotoğraf olarak değil çıkartma olarak gider, çünkü dosya zaten WhatsApp'ın çıkartma biçimindedir (512 × 512 WebP)."],
           "iphone": "iPhone'da", "iphone_text": "Çıkartmaya basılı tut ve Fotoğraflar'a kaydet. Sonra WhatsApp'ta çıkartma panelini aç, çıkartma oluşturmayı seç ve resmi ekle.",
           "web": "Bilgisayarda", "web_text": "<strong>Kaydet</strong>'e tıkla. WhatsApp Web'de mesaj kutusunun yanındaki artıya tıkla, yeni çıkartmayı seç ve dosyayı aç.",
           "keep": "Bir dahaki sefere sakla", "keep_text": "Sohbetteki çıkartmaya dokun ve favorilere ekle. Çıkartma panelindeki yıldızın altında kalır."},
    "ur": {"send": "بھیجیں", "save": "محفوظ کریں", "failed": "نہیں ہو سکا۔ اس کی جگہ محفوظ کریں دبائیں۔", "how": "یہ اسٹیکر WhatsApp پر کیسے بھیجیں",
           "android": "Android پر", "android_steps": ["اسٹیکر کے نیچے <strong>بھیجیں</strong> دبائیں۔", "شیئر مینو میں <strong>WhatsApp</strong> چنیں، پھر چیٹ چنیں۔", "یہ تصویر نہیں بلکہ اسٹیکر بن کر جاتا ہے، کیونکہ فائل پہلے ہی WhatsApp کے اسٹیکر فارمیٹ (512 × 512 WebP) میں ہے۔"],
           "iphone": "iPhone پر", "iphone_text": "اسٹیکر کو دبا کر رکھیں اور Photos میں محفوظ کریں۔ پھر WhatsApp میں اسٹیکر ٹرے کھولیں، نیا اسٹیکر بنانے کا انتخاب کریں اور یہ تصویر چنیں۔",
           "web": "کمپیوٹر پر", "web_text": "<strong>محفوظ کریں</strong> پر کلک کریں۔ WhatsApp Web میں پیغام کے خانے کے پاس پلس پر کلک کریں، نیا اسٹیکر چنیں اور فائل کھولیں۔",
           "keep": "اگلی بار کے لیے رکھ لیں", "keep_text": "چیٹ میں اسٹیکر پر ٹیپ کریں اور اسے پسندیدہ میں شامل کریں۔ پھر وہ اسٹیکر ٹرے میں ستارے کے پیچھے رہتا ہے۔"},
    "fr": {"send": "Envoyer", "save": "Enregistrer", "failed": "Ça n’a pas marché. Utilisez Enregistrer."},
    "de": {"send": "Senden", "save": "Speichern", "failed": "Das hat nicht geklappt. Nimm stattdessen Speichern."},
    "it": {"send": "Invia", "save": "Salva", "failed": "Non ha funzionato. Usa Salva."},
}

NAMES = {
    "tr": {"lol": "Ba dum tss", "whyyy-crying-cat": "Üzgün trombon", "nope": "Yanlış cevap", "omg": "Dan dan daan", "aaah": "Havalı korna", "kya-baat-hai": "Alkış", "thumbs-up": "Ding", "heart-eyes-cat": "Işıltı", "happy-birthday-cake": "Doğum günü şarkısı", "chai": "Çay höpürtüsü", "good-morning-sun": "Sabah kuşları", "good-night-moon": "Ninni"},
    "ur": {"lol": "با ڈم ٹس", "whyyy-crying-cat": "اداس ٹرومبون", "nope": "غلط جواب", "omg": "ڈن ڈن ڈن", "aaah": "ایئر ہارن", "kya-baat-hai": "تالیاں", "thumbs-up": "ڈنگ", "heart-eyes-cat": "چمک", "happy-birthday-cake": "سالگرہ کا گانا", "chai": "چائے کی چسکی", "good-morning-sun": "صبح کی چڑیاں", "good-night-moon": "لوری"},
    "fr": {"lol": "Ba dum tss", "whyyy-crying-cat": "Trombone triste", "nope": "Mauvaise réponse", "omg": "Tin tin tiiin", "aaah": "Corne de brume", "kya-baat-hai": "Applaudissements", "thumbs-up": "Ding", "heart-eyes-cat": "Étincelle", "happy-birthday-cake": "Joyeux anniversaire", "chai": "Gorgée de thé", "good-morning-sun": "Oiseaux du matin", "good-night-moon": "Berceuse"},
    "de": {"lol": "Ba dum tss", "whyyy-crying-cat": "Traurige Posaune", "nope": "Falsche Antwort", "omg": "Dam dam daaam", "aaah": "Drucklufthupe", "kya-baat-hai": "Applaus", "thumbs-up": "Ding", "heart-eyes-cat": "Glitzern", "happy-birthday-cake": "Geburtstagslied", "chai": "Tee schlürfen", "good-morning-sun": "Vögel am Morgen", "good-night-moon": "Schlaflied"},
    "it": {"lol": "Ba dum tss", "whyyy-crying-cat": "Trombone triste", "nope": "Risposta sbagliata", "omg": "Tan tan taaan", "aaah": "Tromba da stadio", "kya-baat-hai": "Applausi", "thumbs-up": "Din", "heart-eyes-cat": "Scintillio", "happy-birthday-cake": "Tanti auguri", "chai": "Sorso di tè", "good-morning-sun": "Uccellini del mattino", "good-night-moon": "Ninna nanna"},
}
# What is in each photo, for its description.
SHOWS = {
    "tr": {"aayein": "şaşkın pug", "nahiii": "ağzı açık kedi", "main-chala": "giden penguen", "kaun-hai-tu": "bakan keçi", "phir-se-bol": "kızgın baykuş", "mujhe-kya": "deve burnu", "monday": "bağıran kedi", "neend": "uyuyan köpek", "jaan-hai-tu": "sarılan iki fok", "uth-jaa": "horoz"},
    "ur": {"aayein": "حیران پگ", "nahiii": "منہ کھولے بلی", "main-chala": "جاتا پینگوئن", "kaun-hai-tu": "گھورتا بکرا", "phir-se-bol": "ناراض الو", "mujhe-kya": "اونٹ کی ناک", "monday": "چیختی بلی", "neend": "سوتا کتا", "jaan-hai-tu": "گلے ملتی دو سیل", "uth-jaa": "مرغا"},
    "fr": {"aayein": "carlin aux yeux ronds", "nahiii": "chat la gueule ouverte", "main-chala": "manchot qui s’en va", "kaun-hai-tu": "chèvre qui fixe", "phir-se-bol": "hibou fâché", "mujhe-kya": "museau de chameau", "monday": "chat qui crie", "neend": "chien endormi", "jaan-hai-tu": "deux phoques enlacés", "uth-jaa": "coq"},
    "de": {"aayein": "Mops mit großen Augen", "nahiii": "Katze mit offenem Maul", "main-chala": "Pinguin, der geht", "kaun-hai-tu": "starrende Ziege", "phir-se-bol": "grimmige Eule", "mujhe-kya": "Kamelnase", "monday": "schreiende Katze", "neend": "schlafender Hund", "jaan-hai-tu": "zwei kuschelnde Robben", "uth-jaa": "Hahn"},
    "it": {"aayein": "carlino con gli occhi sgranati", "nahiii": "gatto a bocca aperta", "main-chala": "pinguino che se ne va", "kaun-hai-tu": "capra che fissa", "phir-se-bol": "gufo arrabbiato", "mujhe-kya": "muso di cammello", "monday": "gatto che urla", "neend": "cane che dorme", "jaan-hai-tu": "due foche abbracciate", "uth-jaa": "gallo"},
}
# The older languages' photos are in meme_pages.SHOWS.

SOUNDS = {
    "tr": {"path": "tr/sesli-cikartma-indir/", "name": "WhatsApp sesli çıkartma indir", "crumb": "Sesli çıkartmalar", "title": "WhatsApp Sesli Çıkartma İndir: 22 Ücretsiz Çıkartma",
        "desc": "22 ücretsiz WhatsApp sesli çıkartması: \"Pazartesi mi?!\" diye bağıran kedi, üzgün trombon, doğum günü şarkısı. Dokunup dinle, resmi ve MP3'ü indir. Filigran yok.",
        "h1": "WhatsApp için sesli çıkartmalar", "lead": "<strong>Dinlemek için bir çıkartmaya dokun</strong>Sonra resmini ve sesini kaydet, WhatsApp'ın kendi çıkartma oluşturucusunda birleştir. Adımlar aşağıda. 22'si de ücretsiz ve filigransız.",
        "hear": "Dinle", "picture": "Resim", "sound": "Ses",
        "packs": {"funny": ("Sesli komik hayvanlar", "Aile grubu için, pazartesiler için ve çok konuşan arkadaş için."), "everyday": ("Her gün için sesler", "Tepkiler, günaydın, iyi geceler ve doğum günü şarkısı.")},
        "steps_h": "WhatsApp'a sesli çıkartma nasıl eklenir?", "steps": ["Çıkartmanın altında <strong>Resim</strong> ile resmi, <strong>Ses</strong> ile MP3'ü kaydet.", "WhatsApp'ta bir sohbet aç, çıkartma panelinden yeni çıkartma oluşturmayı seç ve kaydettiğin resmi ekle.", "Düzenleyicinin üstündeki ses düğmesine dokun ve MP3 dosyasını seç.", "Sesi onayla ve gönder. Çıkartma, sesiyle birlikte çıkartmalarında kalır."],
        "note": "Ses düğmesini görmüyorsan WhatsApp'ı güncelle: özellik Aralık 2026'da herkese açıldı. Ayrıntılar <a href=\"{GUIDE}\">İngilizce rehberde</a>.",
        "app_h": "Dosya kaydetmeden, tek dokunuşla", "app": "Android için ücretsiz <a href=\"{BASE}download/\">Sticker Search</a> uygulamasında Türkçe komik hayvanlar ve bu sesler hazır. <strong>Sesler</strong> sekmesini aç, <strong>WhatsApp’a ekle</strong>'ye dokun: paket, sesleriyle birlikte WhatsApp'ta. Uygulama Türkçe; WhatsApp'ın Aralık 2026 veya sonrası sürümü gerekir.",
        "own_h": "Kendi sesinle yap", "own": "Arkadaşının kahkahası her indirmeden komiktir. Uygulamada fotoğrafını seç, sesini kaydet ya da yazdığını telefonuna okut; sesleri önce dinleyip sonra seçebilirsin.",
        "faq_h": "Sorular", "faq": [("Sesli çıkartmalar bir siteden doğrudan WhatsApp'a eklenir mi?", "Hayır. WhatsApp bir çıkartmanın sesini yalnızca kendi oluşturucusundan ya da telefondaki bir uygulamanın paketinden alır. Site sana resmi ve sesi verir, sen birleştirirsin."), ("Ücretsiz mi?", "Evet, göndermek, kaydetmek ve paylaşmak için. Filigran ve üyelik yok."), ("Çıkartmam neden ses çıkarmıyor?", "Sesli çıkartmalar dokunulana kadar sessizdir. Dokununca da ses yoksa medya sesini aç ve iki telefonda da WhatsApp'ı güncelle.")],
        "card": ("Dokun dinle · resim ve MP3 · ücretsiz", "WhatsApp için 22 sesli çıkartma")},
    "ur": {"path": "ur/sound-stickers/", "name": "آواز والے WhatsApp اسٹیکرز", "crumb": "آواز والے اسٹیکرز", "title": "آواز والے WhatsApp اسٹیکرز ڈاؤن لوڈ کریں: 22 مفت",
        "desc": "WhatsApp کے لیے آواز والے 22 مفت اسٹیکرز: پیر پر چیختی بلی، اداس ٹرومبون، سالگرہ کا گانا۔ ٹیپ کر کے سنیں، تصویر اور MP3 ڈاؤن لوڈ کریں، بغیر واٹر مارک۔",
        "h1": "WhatsApp کے لیے آواز والے اسٹیکرز", "lead": "<strong>سننے کے لیے اسٹیکر پر ٹیپ کریں</strong>پھر اس کی تصویر اور آواز محفوظ کریں اور WhatsApp کے اپنے اسٹیکر میکر میں جوڑ دیں۔ طریقہ نیچے ہے۔ سب 22 مفت ہیں اور کسی پر واٹر مارک نہیں۔",
        "hear": "سنیں", "picture": "تصویر", "sound": "آواز",
        "packs": {"funny": ("آواز والے مزے دار جانور", "فیملی گروپ کے لیے، پیر کے دن کے لیے، اور بہت بولنے والے دوست کے لیے۔"), "everyday": ("روز کی آوازیں", "ردعمل، صبح بخیر، شب بخیر اور سالگرہ کا گانا۔")},
        "steps_h": "WhatsApp میں آواز والا اسٹیکر کیسے لگائیں", "steps": ["اسٹیکر کے نیچے <strong>تصویر</strong> سے تصویر اور <strong>آواز</strong> سے MP3 محفوظ کریں۔", "WhatsApp میں کوئی چیٹ کھولیں، اسٹیکر ٹرے سے نیا اسٹیکر بنانا چنیں اور محفوظ کی ہوئی تصویر لگائیں۔", "ایڈیٹر کے اوپر آواز کا بٹن دبائیں اور MP3 فائل چنیں۔", "آواز کی تصدیق کریں اور بھیج دیں۔ اسٹیکر اپنی آواز کے ساتھ آپ کے اسٹیکرز میں رہے گا۔"],
        "note": "آواز کا بٹن نظر نہ آئے تو WhatsApp اپ ڈیٹ کریں: یہ فیچر دسمبر 2026 میں سب کے لیے آیا۔ تفصیل <a href=\"{GUIDE}\">انگریزی گائیڈ</a> میں ہے۔",
        "app_h": "فائلیں محفوظ کیے بغیر، ایک ٹیپ میں", "app": "Android کی مفت <a href=\"{BASE}download/\">Sticker Search</a> ایپ میں اردو کے مزے دار جانور اور یہ آوازیں پہلے سے موجود ہیں۔ آوازوں والا ٹیب کھولیں اور <strong>WhatsApp میں شامل کریں</strong> دبائیں: پورا پیک آواز سمیت WhatsApp میں۔ ایپ اردو میں ہے؛ دسمبر 2026 یا بعد کا WhatsApp چاہیے۔",
        "own_h": "اپنی آواز میں بنائیں", "own": "دوست کی ہنسی کسی بھی ڈاؤن لوڈ سے زیادہ مزے دار ہے۔ ایپ میں تصویر چنیں، اپنی آواز ریکارڈ کریں، یا لکھے ہوئے الفاظ فون سے بلوائیں؛ ہر آواز پہلے سن کر چن سکتے ہیں۔",
        "faq_h": "سوال جواب", "faq": [("کیا ویب سائٹ سے آواز والا اسٹیکر سیدھا WhatsApp میں جا سکتا ہے؟", "نہیں۔ WhatsApp اسٹیکر کی آواز صرف اپنے اسٹیکر میکر سے یا فون کی کسی ایپ کے پیک سے لیتا ہے۔ ویب سائٹ تصویر اور آواز دیتی ہے، جوڑنا آپ کو ہوتا ہے۔"), ("کیا یہ مفت ہیں؟", "جی ہاں، بھیجنے، محفوظ کرنے اور شیئر کرنے کے لیے، بغیر واٹر مارک اور بغیر سائن اپ۔"), ("میرے اسٹیکر سے آواز کیوں نہیں آتی؟", "آواز والے اسٹیکر ٹیپ کرنے تک خاموش رہتے ہیں۔ ٹیپ پر بھی آواز نہ آئے تو میڈیا والیوم بڑھائیں اور دونوں فونز پر WhatsApp اپ ڈیٹ کریں۔")],
        "card": ("ٹیپ کر کے سنیں · تصویر اور MP3 · مفت", "WhatsApp کے لیے آواز والے 22 اسٹیکرز")},
    "fr": {"path": "fr/stickers-sonores-whatsapp/", "name": "Stickers sonores WhatsApp à télécharger", "crumb": "Stickers sonores", "title": "Stickers WhatsApp avec son à télécharger : 22 gratuits",
        "desc": "22 stickers WhatsApp avec son, gratuits : le chat du lundi, le trombone triste, joyeux anniversaire. Touchez pour écouter, prenez l’image et le MP3, sans filigrane.",
        "h1": "Stickers WhatsApp avec son à télécharger", "lead": "<strong>Touchez un sticker pour l’entendre</strong>Enregistrez ensuite son image et son audio, puis réunissez-les dans le créateur de stickers de WhatsApp : les étapes sont plus bas. Les 22 sont gratuits et sans filigrane.",
        "hear": "Écouter", "picture": "Image", "sound": "Son",
        "packs": {"funny": ("Animaux rigolos avec son", "Pour le groupe, pour les lundis et pour l’ami qui parle trop."), "everyday": ("Des sons pour tous les jours", "Réactions, bonjour, bonne nuit et une chanson d’anniversaire.")},
        "steps_h": "Comment ajouter un sticker avec son dans WhatsApp", "steps": ["Sous un sticker, touchez <strong>Image</strong> pour enregistrer l’image et <strong>Son</strong> pour enregistrer son MP3.", "Dans WhatsApp, ouvrez une discussion, puis les stickers, choisissez de créer un sticker et sélectionnez l’image enregistrée.", "Touchez le bouton du son en haut de l’éditeur et choisissez le fichier MP3.", "Validez le son et envoyez. Le sticker reste dans vos stickers avec son audio."],
        "note": "Pas de bouton du son ? Mettez WhatsApp à jour : la fonction est ouverte à tous depuis décembre 2026. Tout est expliqué dans le <a href=\"{GUIDE}\">guide en anglais</a>.",
        "app_h": "Sans enregistrer de fichiers, en une touche", "app": "L’app gratuite <a href=\"{BASE}download/\">Sticker Search</a> pour Android contient les animaux rigolos en français et ces sons. Ouvrez l’onglet <strong>Sons</strong> et touchez <strong>Ajouter à WhatsApp</strong> : tout le paquet arrive avec son audio. L’app est en français et demande un WhatsApp de décembre 2026 ou plus récent.",
        "own_h": "Faites le vôtre", "own": "Le rire d’un ami bat tous les téléchargements. Dans l’app, choisissez une photo, enregistrez votre voix, ou faites lire votre texte par le téléphone : vous écoutez chaque voix avant de choisir.",
        "faq_h": "Questions", "faq": [("Peut-on ajouter un sticker sonore à WhatsApp depuis un site ?", "Non. WhatsApp ne prend le son d’un sticker que dans son propre créateur ou dans le paquet d’une app installée sur le téléphone. Un site peut donner l’image et le son, que vous réunissez ensuite."), ("Est-ce gratuit ?", "Oui, pour envoyer, enregistrer et partager, sans filigrane ni inscription."), ("Pourquoi mon sticker ne fait-il aucun bruit ?", "Un sticker sonore reste muet tant qu’on ne le touche pas. S’il reste muet ensuite, montez le volume des médias et mettez WhatsApp à jour sur les deux téléphones.")],
        "card": ("Touchez pour écouter · image et MP3 · gratuit", "22 stickers WhatsApp avec son")},
    "de": {"path": "de/whatsapp-sticker-mit-ton/", "name": "WhatsApp-Sticker mit Ton herunterladen", "crumb": "Sticker mit Ton", "title": "WhatsApp-Sticker mit Ton herunterladen: 22 kostenlos",
        "desc": "22 kostenlose WhatsApp-Sticker mit Ton: die Montagskatze, die traurige Posaune, ein Geburtstagslied. Antippen und anhören, Bild und MP3 laden, ohne Wasserzeichen.",
        "h1": "WhatsApp-Sticker mit Ton zum Herunterladen", "lead": "<strong>Tippe auf einen Sticker, um ihn zu hören</strong>Dann speichere Bild und Ton und füge sie im Sticker-Editor von WhatsApp zusammen: Die Schritte stehen unten. Alle 22 sind kostenlos und ohne Wasserzeichen.",
        "hear": "Anhören", "picture": "Bild", "sound": "Ton",
        "packs": {"funny": ("Lustige Tiere mit Ton", "Für die Gruppe, für Montage und für den Freund, der zu viel redet."), "everyday": ("Töne für jeden Tag", "Reaktionen, guten Morgen, gute Nacht und ein Geburtstagslied.")},
        "steps_h": "So kommt ein Sticker mit Ton in WhatsApp", "steps": ["Tippe unter einem Sticker auf <strong>Bild</strong>, um das Bild zu speichern, und auf <strong>Ton</strong> für die MP3.", "Öffne in WhatsApp einen Chat, dann die Sticker, erstelle einen neuen Sticker und wähle das gespeicherte Bild.", "Tippe oben im Editor auf die Ton-Taste und wähle die MP3-Datei.", "Bestätige den Ton und sende ihn. Der Sticker bleibt mit seinem Ton bei deinen Stickern."],
        "note": "Keine Ton-Taste zu sehen? Aktualisiere WhatsApp: Die Funktion gibt es seit Dezember 2026 für alle. Mehr steht in der <a href=\"{GUIDE}\">englischen Anleitung</a>.",
        "app_h": "Ohne Dateien, mit einem Tipp", "app": "In der kostenlosen App <a href=\"{BASE}download/\">Sticker Search</a> für Android sind die lustigen Tiere auf Deutsch und diese Töne schon drin. Öffne <strong>Töne</strong> und tippe auf <strong>Zu WhatsApp hinzufügen</strong>: Das ganze Paket kommt samt Ton. Die App ist auf Deutsch und braucht ein WhatsApp ab Dezember 2026.",
        "own_h": "Mach deinen eigenen", "own": "Das Lachen eines Freundes schlägt jeden Download. Wähle in der App ein Foto, nimm deine Stimme auf oder lass das Handy deinen Text sprechen: Jede Stimme kannst du vorher anhören.",
        "faq_h": "Fragen", "faq": [("Kann ich Sticker mit Ton direkt von einer Website zu WhatsApp hinzufügen?", "Nein. WhatsApp nimmt den Ton eines Stickers nur aus dem eigenen Editor oder aus dem Paket einer App auf dem Handy. Eine Website kann Bild und Ton liefern, zusammenfügen musst du sie selbst."), ("Sind die Sticker kostenlos?", "Ja, zum Senden, Speichern und Teilen, ohne Wasserzeichen und ohne Anmeldung."), ("Warum höre ich bei meinem Sticker nichts?", "Sticker mit Ton sind stumm, bis jemand darauf tippt. Bleibt es dann still, stell die Medienlautstärke höher und aktualisiere WhatsApp auf beiden Handys.")],
        "card": ("Antippen und hören · Bild und MP3 · gratis", "22 WhatsApp-Sticker mit Ton")},
    "it": {"path": "it/sticker-con-audio-whatsapp/", "name": "Sticker con audio per WhatsApp da scaricare", "crumb": "Sticker con audio", "title": "Sticker con audio per WhatsApp da scaricare: 22 gratis",
        "desc": "22 sticker con audio per WhatsApp, gratis: il gatto del lunedì, il trombone triste, tanti auguri. Tocca per ascoltare, scarica immagine e MP3, senza filigrana.",
        "h1": "Sticker con audio per WhatsApp da scaricare", "lead": "<strong>Tocca uno sticker per ascoltarlo</strong>Poi salva l’immagine e il suono e uniscili nel creatore di sticker di WhatsApp: i passaggi sono più sotto. Tutti e 22 sono gratis e senza filigrana.",
        "hear": "Ascolta", "picture": "Immagine", "sound": "Suono",
        "packs": {"funny": ("Animali buffi con audio", "Per il gruppo, per i lunedì e per l’amico che parla troppo."), "everyday": ("Suoni per tutti i giorni", "Reazioni, buongiorno, buonanotte e la canzone di compleanno.")},
        "steps_h": "Come aggiungere uno sticker con audio a WhatsApp", "steps": ["Sotto uno sticker, tocca <strong>Immagine</strong> per salvare l’immagine e <strong>Suono</strong> per salvare il suo MP3.", "In WhatsApp apri una chat, poi gli sticker, scegli di crearne uno nuovo e seleziona l’immagine salvata.", "Tocca il pulsante del suono in alto nell’editor e scegli il file MP3.", "Conferma il suono e invia. Lo sticker resta tra i tuoi sticker con il suo audio."],
        "note": "Non vedi il pulsante del suono? Aggiorna WhatsApp: la funzione è aperta a tutti da dicembre 2026. I dettagli sono nella <a href=\"{GUIDE}\">guida in inglese</a>.",
        "app_h": "Senza salvare file, con un tocco", "app": "L’app gratuita <a href=\"{BASE}download/\">Sticker Search</a> per Android ha già gli animali buffi in italiano e questi suoni. Apri <strong>Suoni</strong> e tocca <strong>Aggiungi a WhatsApp</strong>: arriva tutto il pacchetto, con l’audio. L’app è in italiano e richiede un WhatsApp di dicembre 2026 o successivo.",
        "own_h": "Creane uno tuo", "own": "La risata di un amico batte qualsiasi download. Nell’app scegli una foto, registra la tua voce o fai leggere il testo al telefono: ogni voce si può ascoltare prima di sceglierla.",
        "faq_h": "Domande", "faq": [("Si può aggiungere uno sticker con audio a WhatsApp da un sito?", "No. WhatsApp prende il suono di uno sticker solo dal proprio creatore o dal pacchetto di un’app installata sul telefono. Un sito può dare immagine e suono, che poi unisci tu."), ("Sono gratis?", "Sì, da inviare, salvare e condividere, senza filigrana e senza registrazione."), ("Perché il mio sticker non suona?", "Gli sticker con audio sono muti finché non li tocchi. Se anche così non si sente nulla, alza il volume dei contenuti multimediali e aggiorna WhatsApp su entrambi i telefoni.")],
        "card": ("Tocca per ascoltare · immagine e MP3 · gratis", "22 sticker con audio per WhatsApp")},
}

# The older download pages since 0.9: more stickers on the page, and an app that speaks their language.
# total on the page; heading and line for the animals; what the app brings.
MORE = {
    "en": (42, ("Funny animals with sound", "For the group chat, for Mondays and for the friend who won't stop typing."),
           "The free <a href=\"{BASE}download/\">Sticker Search app</a> for Android has 207 ready-made sound stickers in 16 languages, and adds a whole pack to WhatsApp's own sticker tray with one tap, each with its sound. Open <strong>Sounds</strong> and tap <strong>Add to WhatsApp</strong>. It needs WhatsApp from December 2026 or newer."),
    "es": (42, ("Animales graciosos con sonido", "Para el grupo, para los lunes y para quien no deja de escribir."),
           "La app gratuita <a href=\"{BASE}download/\">Sticker Search</a> para Android, en español, trae 207 stickers con sonido en 16 idiomas y añade un paquete entero a WhatsApp con un toque, cada uno con su audio. Abre <strong>Sounds</strong> y toca <strong>Add to WhatsApp</strong>. Necesita un WhatsApp de diciembre de 2026 o posterior."),
    "pt": (42, ("Bichos engraçados com som", "Para o grupo, para as segundas e para quem não para de digitar."),
           "O app gratuito <a href=\"{BASE}download/\">Sticker Search</a> para Android, em português, traz 207 figurinhas com som em 16 idiomas e coloca um pacote inteiro no WhatsApp com um toque, cada uma com o seu áudio. Abra <strong>Sounds</strong> e toque em <strong>Add to WhatsApp</strong>. Precisa de um WhatsApp de dezembro de 2026 ou mais novo."),
    "id": (42, ("Hewan lucu bersuara", "Buat grup, buat hari Senin, dan buat teman yang mengetik terus."),
           "Aplikasi gratis <a href=\"{BASE}download/\">Sticker Search</a> untuk Android, berbahasa Indonesia, membawa 207 stiker suara dalam 16 bahasa dan memasukkan satu paket penuh ke WhatsApp dengan sekali ketuk, lengkap dengan suaranya. Buka <strong>Sounds</strong> lalu ketuk <strong>Add to WhatsApp</strong>. Perlu WhatsApp Desember 2026 atau lebih baru."),
    "ar": (42, ("حيوانات مضحكة بأصواتها", "للمجموعة، وليوم الدوام، ولمن لا يتوقف عن الكتابة."),
           "تطبيق <a href=\"{BASE}download/\">Sticker Search</a> المجاني لأندرويد، وهو بالعربية، فيه 207 ملصقات صوتية بـ16 لغة، ويضيف حزمة كاملة إلى واتساب بضغطة واحدة، كل ملصق مع صوته. افتح <strong>Sounds</strong> واضغط <strong>Add to WhatsApp</strong>. يحتاج إلى واتساب من ديسمبر 2026 أو أحدث."),
    "hi": (57, ("देसी मीम, आवाज़ के साथ", "Aayein, kaun hai tu, phir se bol: रोज़ के जवाब, असली आवाज़ के साथ।"),
           "Android का मुफ़्त <a href=\"{BASE}download/\">Sticker Search ऐप</a>, जो हिन्दी और Hinglish में भी है, 207 साउंड स्टिकर के साथ आता है और पूरा पैक एक टैप में WhatsApp में जोड़ देता है, हर स्टिकर अपनी आवाज़ के साथ। <strong>Sounds</strong> खोलिए और <strong>Add to WhatsApp</strong> दबाइए। दिसंबर 2026 या नया WhatsApp चाहिए।"),
}
