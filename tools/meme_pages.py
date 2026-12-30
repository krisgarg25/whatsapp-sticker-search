"""
Words for the photo sticker pages: funny ones with sound, desi memes, and good morning / good night.
tools/build_site.py lays them out; the stickers come from web_memes.py and the app's own packs.

Why these pages (Search Console, 28 days to 28 Dec 2026: 138 clicks, 4.7K impressions): pages with
stickers to take, in the reader's own language, bring nearly all the clicks (Spanish and Portuguese New
Year, Arabic and Indonesian "sound stickers to download"), and people ask for funny ones by name
("stiker suara lucu", "stiker wa bersuara lucu link"). Good morning and good night are sent all year.
"""
from release import since
from meme_words import DAY, FUNNY

# Order within a page, and what each sticker shows, for the picture's description.
SHOWS = {
    "en": {"aayein": "wide-eyed black pug", "kaun-hai-tu": "goat staring", "dekh-lunga": "white cat glaring", "nahiii": "cat with its mouth wide open", "phir-se-bol": "cross owl", "main-chala": "penguin walking off",
           "dimaag-ka-dahi": "gorilla scratching its head", "mujhe-kya": "camel's nose up close", "monday": "black and white cat screaming", "kaam-chal-raha": "chimpanzee at a typewriter", "neend": "dog asleep",
           "uth-jaa": "rooster", "so-jaa": "sleepy puppy", "kitna-bolta-hai": "tabby cat yawning", "diet-kal-se": "round seal", "hum-dost-the": "two hippos arguing", "party-kab-dega": "pug puppy looking up",
           "thand": "pug in a red jumper", "jaan-hai-tu": "two seals cuddling", "soch-le": "cat looking over its shoulder", "gang": "penguins marching", "aaj-nahi-yaar": "ginger cat asleep on a sofa", "raat-bhar-jaaga": "tired snowy owl"},
    "hi": {"kaun-hai-tu": "घूरता बकरा", "nahiii": "मुँह फाड़े बिल्ली", "uth-jaa": "मुर्गा", "so-jaa": "नींद में पिल्ला", "neend": "सोता कुत्ता", "party-kab-dega": "ऊपर देखता पग", "jaan-hai-tu": "लिपटी हुई दो सील",
           "gang": "चलते हुए पेंगुइन", "aaj-nahi-yaar": "सोफ़े पर सोती बिल्ली", "raat-bhar-jaaga": "थका हुआ उल्लू", "diet-kal-se": "गोल-मटोल सील"},
    "es": {"aayein": "pug negro con los ojos muy abiertos", "kaun-hai-tu": "cabra mirando fijamente", "dekh-lunga": "gato blanco con mirada asesina", "nahiii": "gato con la boca abierta", "phir-se-bol": "búho enfadado", "main-chala": "pingüino que se va",
           "dimaag-ka-dahi": "gorila rascándose la cabeza", "mujhe-kya": "hocico de camello", "monday": "gato gritando", "kaam-chal-raha": "chimpancé con una máquina de escribir", "neend": "perro dormido",
           "uth-jaa": "gallo", "so-jaa": "cachorro con sueño", "kitna-bolta-hai": "gato bostezando", "diet-kal-se": "foca redonda", "hum-dost-the": "dos hipopótamos discutiendo", "party-kab-dega": "cachorro de pug",
           "thand": "pug con jersey rojo", "jaan-hai-tu": "dos focas abrazadas", "soch-le": "gato mirando de reojo", "gang": "pingüinos en fila", "aaj-nahi-yaar": "gato dormido en el sofá", "raat-bhar-jaaga": "búho cansado"},
    "pt": {"aayein": "pug preto de olhos arregalados", "kaun-hai-tu": "cabra encarando", "dekh-lunga": "gato branco de cara fechada", "nahiii": "gato de boca aberta", "phir-se-bol": "coruja brava", "main-chala": "pinguim indo embora",
           "dimaag-ka-dahi": "gorila coçando a cabeça", "mujhe-kya": "focinho de camelo", "monday": "gato gritando", "kaam-chal-raha": "chimpanzé na máquina de escrever", "neend": "cachorro dormindo",
           "uth-jaa": "galo", "so-jaa": "filhote com sono", "kitna-bolta-hai": "gato bocejando", "diet-kal-se": "foca redonda", "hum-dost-the": "dois hipopótamos brigando", "party-kab-dega": "filhote de pug",
           "thand": "pug de blusa vermelha", "jaan-hai-tu": "duas focas abraçadas", "soch-le": "gato olhando de lado", "gang": "pinguins em fila", "aaj-nahi-yaar": "gato dormindo no sofá", "raat-bhar-jaaga": "coruja cansada"},
    "id": {"aayein": "pug hitam melotot", "kaun-hai-tu": "kambing menatap", "dekh-lunga": "kucing putih melirik tajam", "nahiii": "kucing menganga", "phir-se-bol": "burung hantu kesal", "main-chala": "penguin pergi",
           "dimaag-ka-dahi": "gorila garuk kepala", "mujhe-kya": "moncong unta", "monday": "kucing menjerit", "kaam-chal-raha": "simpanse mengetik", "neend": "anjing tidur",
           "uth-jaa": "ayam jago", "so-jaa": "anak anjing mengantuk", "kitna-bolta-hai": "kucing menguap", "diet-kal-se": "anjing laut gemuk", "hum-dost-the": "dua kuda nil bertengkar", "party-kab-dega": "anak pug",
           "thand": "pug pakai baju merah", "jaan-hai-tu": "dua anjing laut berpelukan", "soch-le": "kucing menoleh", "gang": "penguin berbaris", "aaj-nahi-yaar": "kucing tidur di sofa", "raat-bhar-jaaga": "burung hantu lelah"},
    "ar": {"aayein": "كلب بعينين واسعتين", "kaun-hai-tu": "ماعز يحدّق", "dekh-lunga": "قطة بيضاء غاضبة", "nahiii": "قطة تفتح فمها", "phir-se-bol": "بومة منزعجة", "main-chala": "بطريق يمشي",
           "dimaag-ka-dahi": "غوريلا تحكّ رأسها", "mujhe-kya": "أنف جمل عن قرب", "monday": "قطة تصرخ", "kaam-chal-raha": "شمبانزي على آلة كاتبة", "neend": "كلب نائم",
           "uth-jaa": "ديك", "so-jaa": "جرو نعسان", "kitna-bolta-hai": "قطة تتثاءب", "diet-kal-se": "فقمة سمينة", "hum-dost-the": "فرسا نهر يتشاجران", "party-kab-dega": "جرو ينظر للأعلى",
           "thand": "كلب بسترة حمراء", "jaan-hai-tu": "فقمتان متعانقتان", "soch-le": "قطة تنظر جانبًا"},
}


def said(lang, words):
    """The caption as a name: "WAIT, WHAT?!" becomes "Wait, what?!"."""
    t = words.replace("/", " ")
    return t if lang == "ar" or not t.isupper() else t[0] + t[1:].lower() if t[0].isalnum() else t[:2] + t[2:].lower()


# ---- funny stickers with sound: pictures from the web set, sounds shared with the app's meme packs ----
FUN = {
    "en": {"path": "stickers/funny/", "name": "Funny WhatsApp stickers", "crumb": "Funny", "title": "Funny WhatsApp Stickers With Sound: 20 Free to Send",
           "desc": "20 funny animal stickers for WhatsApp, each with its own sound: a goat asking who are you, a cat screaming Monday, a snoring dog. Free, no app, no watermark.",
           "h1": "Funny WhatsApp stickers, with sound", "lead": "<strong>Tap a sticker to hear it, then Send</strong>On Android, Send puts the sticker straight into a chat. To send it with its sound, save the picture and the sound and join them in WhatsApp's own sticker maker; the steps are below.",
           "grid": "20 reactions from animals who have had enough", "grid_p": "For the group chat, for Mondays and for the friend who types too much.",
           "own": "Put your own face on it", "own_p": "Funnier still is a sticker of someone you know. Turn a photo into one with the <a href=\"{BASE}whatsapp-sticker-maker/\">online sticker maker</a>, or give it your voice with the <a href=\"{BASE}sound-stickers/\">sound sticker guide</a>. For Hinglish ones, see the <a href=\"{BASE}stickers/desi-memes/\">desi meme stickers</a>.",
           "faq": [("Are these stickers free?", "Yes, to send, save and share, with no watermark and nothing to sign up for. The photos are in the public domain or under CC0; the captions and most of the sounds were made for this site."),
                   ("Do the stickers arrive with their sound?", "When you tap Send here, the picture arrives as a silent sticker, because WhatsApp takes no sound from a website. Save the picture and the sound, open Create sticker in WhatsApp, pick the picture, tap the sound button and choose the file. It then plays when someone taps it."),
                   ("Do they work on iPhone?", "Yes. Touch and hold a picture to save it, then choose Create sticker in WhatsApp and pick it from your photos.")],
           "card": ["20 animals · 20 sounds · free", "Funny WhatsApp stickers with sound"]},
    "es": {"path": "es/stickers-graciosos/", "name": "Stickers graciosos con audio", "crumb": "Graciosos", "title": "Stickers graciosos para WhatsApp con audio: 20 gratis",
           "desc": "20 stickers graciosos de animales para WhatsApp, cada uno con su sonido: la cabra curiosa, el gato de los lunes, el perro que ronca. Gratis, sin marca.",
           "h1": "Stickers graciosos para WhatsApp, con audio", "lead": "<strong>Toca un sticker para oírlo y luego Enviar</strong>En Android, Enviar lo manda directo a un chat. Para que llegue con su sonido, guarda la imagen y el audio y júntalos en el creador de WhatsApp: los pasos están abajo.",
           "grid": "20 animales que ya no pueden más", "grid_p": "Para el grupo, para los lunes y para quien no deja de hablar.",
           "own": "Haz uno con tu cara", "own_p": "Más gracioso todavía es un sticker de alguien que conoces. Conviértelo desde una foto con el <a href=\"{BASE}es/crear-stickers-whatsapp/\">creador de stickers online</a>, o ponle tu voz con la <a href=\"{GUIDE}\">guía de stickers con audio</a>.",
           "faq": [("¿Son gratis?", "Sí: para enviar, guardar y compartir, sin marca de agua ni registro. Las fotos son de dominio público o CC0; los textos y casi todos los sonidos se hicieron para esta web."),
                   ("¿Llegan con sonido?", "Con Enviar, la imagen llega como sticker sin sonido, porque WhatsApp no acepta audio desde una web. Guarda la imagen y el sonido, abre Crear sticker en WhatsApp, elige la imagen, toca el botón de sonido y selecciona el archivo. Así suena al tocarlo."),
                   ("¿Funcionan en iPhone?", "Sí. Mantén pulsada la imagen para guardarla y elígela en Crear sticker, dentro de WhatsApp.")],
           "card": ["20 animales · 20 sonidos · gratis", "Stickers graciosos para WhatsApp con audio"]},
    "pt": {"path": "pt/figurinhas-engracadas/", "name": "Figurinhas engraçadas com som", "crumb": "Engraçadas", "title": "Figurinhas engraçadas para WhatsApp com som: 20 grátis",
           "desc": "20 figurinhas engraçadas de animais para WhatsApp, cada uma com seu som: a cabra curiosa, o gato da segunda-feira, o cachorro que ronca. Grátis, sem marca.",
           "h1": "Figurinhas engraçadas para WhatsApp, com som", "lead": "<strong>Toque numa figurinha para ouvir e depois em Enviar</strong>No Android, Enviar manda direto para a conversa. Para ela chegar com som, salve a imagem e o áudio e junte os dois no criador do WhatsApp: os passos estão abaixo.",
           "grid": "20 bichos que já deram o que tinham que dar", "grid_p": "Para o grupo da família, para a segunda-feira e para quem fala demais.",
           "own": "Faça uma com a sua cara", "own_p": "Mais engraçada ainda é a figurinha de alguém que você conhece. Transforme uma foto com o <a href=\"{BASE}pt/criar-figurinhas-whatsapp/\">criador de figurinhas online</a>, ou coloque a sua voz com o <a href=\"{GUIDE}\">guia de figurinhas com som</a>.",
           "faq": [("São grátis?", "Sim: para enviar, salvar e compartilhar, sem marca d'água e sem cadastro. As fotos são de domínio público ou CC0; os textos e quase todos os sons foram feitos para este site."),
                   ("Elas chegam com som?", "Pelo botão Enviar, a imagem chega como figurinha sem som, porque o WhatsApp não aceita áudio vindo de um site. Salve a imagem e o som, abra Criar figurinha no WhatsApp, escolha a imagem, toque no botão de som e selecione o arquivo. Aí ela toca quando alguém encosta nela."),
                   ("Funcionam no iPhone?", "Sim. Segure o dedo na imagem para salvar e escolha-a em Criar figurinha, dentro do WhatsApp.")],
           "card": ["20 bichos · 20 sons · grátis", "Figurinhas engraçadas para WhatsApp com som"]},
    "id": {"path": "id/stiker-lucu-bersuara/", "name": "Stiker WA lucu bersuara", "crumb": "Stiker lucu", "title": "Stiker WA Lucu Bersuara: 20 Gratis, Langsung Kirim",
           "desc": "20 stiker WA lucu bersuara: kambing tanya kamu siapa, kucing benci Senin, anjing mendengkur. Tekan untuk dengar, kirim atau download gratis, tanpa watermark.",
           "h1": "Stiker WA lucu bersuara", "lead": "<strong>Tekan stiker untuk mendengar, lalu Kirim</strong>Di Android, tombol Kirim langsung mengirim stikernya ke chat. Supaya ada suaranya, simpan gambar dan suaranya lalu gabungkan di pembuat stiker WhatsApp. Langkahnya ada di bawah.",
           "grid": "20 hewan yang sudah capek", "grid_p": "Buat grup, buat hari Senin, dan buat teman yang chat-nya kepanjangan.",
           "own": "Buat dari foto temanmu", "own_p": "Yang paling lucu tetap stiker wajah orang yang kamu kenal. Ubah fotonya dengan <a href=\"{BASE}id/buat-stiker-wa/\">pembuat stiker online</a>, atau tambahkan suaramu lewat <a href=\"{GUIDE}\">panduan stiker suara</a>.",
           "faq": [("Apakah stiker ini gratis?", "Ya, bebas dikirim, disimpan, dan dibagikan, tanpa watermark dan tanpa daftar. Fotonya domain publik atau CC0; tulisan dan hampir semua suaranya dibuat untuk situs ini."),
                   ("Apakah stikernya terkirim dengan suara?", "Lewat tombol Kirim, gambarnya sampai sebagai stiker tanpa suara, karena WhatsApp tidak menerima suara dari situs web. Simpan gambar dan suaranya, buka Buat stiker di WhatsApp, pilih gambarnya, tekan tombol suara, lalu pilih filenya. Setelah itu stiker berbunyi saat ditekan."),
                   ("Bisa dipakai di iPhone?", "Bisa. Tekan lama gambarnya untuk menyimpan, lalu pilih di Buat stiker di WhatsApp.")],
           "card": ["20 hewan · 20 suara · gratis", "Stiker WA lucu bersuara"]},
    "ar": {"path": "ar/mulsaqat-mudhika/", "name": "ملصقات واتساب مضحكة بصوت", "crumb": "ملصقات مضحكة", "title": "ملصقات واتساب مضحكة بصوت: 20 ملصقًا مجانًا للتنزيل",
           "desc": "20 ملصقًا مضحكًا للواتساب مع أصواتها: ماعز يسأل مين أنت، قطة تصرخ، وكلب يشخر. اضغط لتسمع ثم أرسل أو نزّل مجانًا وبدون علامة مائية.",
           "h1": "ملصقات واتساب مضحكة بصوت", "lead": "<strong>اضغط على الملصق لتسمعه ثم أرسله</strong>على أندرويد، يرسل زر الإرسال الملصق مباشرة إلى المحادثة. ولكي يصل مع صوته، احفظ الصورة والصوت واجمعهما في صانع الملصقات داخل واتساب. الخطوات في الأسفل.",
           "grid": "20 حيوانًا نفد صبرها", "grid_p": "لمجموعة العائلة، وليوم الدوام، ولصديقك الذي لا يتوقف عن الكلام.",
           "own": "اصنع ملصقًا بصوتك", "own_p": "أجمل من أي تنزيل ملصق لشخص تعرفه وبصوتك أنت. يشرح <a href=\"{GUIDE}\">دليل الملصقات الصوتية</a> الطريقة خطوة بخطوة.",
           "faq": [("هل الملصقات مجانية؟", "نعم، للإرسال والحفظ والمشاركة، بلا علامة مائية ولا تسجيل. الصور من الملكية العامة أو برخصة CC0، والعبارات ومعظم الأصوات صُنعت لهذا الموقع."),
                   ("هل تصل الملصقات مع صوتها؟", "عبر زر الإرسال تصل الصورة كملصق بلا صوت، لأن واتساب لا يأخذ الصوت من المواقع. احفظ الصورة والصوت، وافتح إنشاء ملصق في واتساب، واختر الصورة، ثم اضغط زر الصوت واختر الملف. بعدها يعمل الصوت عند الضغط على الملصق."),
                   ("هل تعمل على آيفون؟", "نعم. اضغط مطولًا على الصورة لحفظها، ثم اخترها من إنشاء ملصق داخل واتساب.")],
           "card": ["20 حيوانًا · 20 صوتًا · مجانًا", "ملصقات واتساب مضحكة بصوت"]},
}

# ---- the app's own meme packs, in English and in Hindi ----
IN_APP = {"en": since("0.8", "All 35 are in the free <a href=\"{BASE}download/\">Sticker Search app</a> for Android, as three packs. Open its <strong>Sounds</strong> tab, tap <strong>Add to WhatsApp</strong>, and each sticker is in WhatsApp's own tray with its sound.",
                      "The next version of the free <a href=\"{BASE}download/\">Sticker Search app</a> for Android, 0.8, brings all 35 as three packs that go into WhatsApp with one tap, sound included. It is waiting for Google Play's review. Today's version has 22 other sound stickers ready."),
          "hi": since("0.8", "सभी 35 स्टिकर Android के मुफ़्त <a href=\"{BASE}download/\">Sticker Search ऐप</a> में तीन पैक में मिलते हैं। <strong>Sounds</strong> टैब खोलिए, <strong>Add to WhatsApp</strong> दबाइए, और हर स्टिकर आवाज़ के साथ WhatsApp में।",
                      "Android के मुफ़्त <a href=\"{BASE}download/\">Sticker Search ऐप</a> के अगले वर्शन 0.8 में ये सभी 35 तीन पैक में आएँगे और एक टैप में आवाज़ के साथ WhatsApp में जुड़ेंगे। वह अभी Google Play की जाँच में है। आज वाले वर्शन में 22 दूसरे साउंड स्टिकर तैयार हैं।")}
DESI = {
    "en": {"path": "stickers/desi-memes/", "name": "Desi meme stickers", "crumb": "Desi memes", "title": "Desi Meme Stickers for WhatsApp, With Sound: 35 Free",
           "desc": "35 desi meme stickers for WhatsApp with sound: Sir network issue hai, Gayi bhains paani mein, Party kab dega, Hum toh dost the. Free Hinglish stickers, no watermark.",
           "h1": "Desi meme stickers for WhatsApp, with sound", "lead": "<strong>Tap one to hear it, then Send</strong>35 Hinglish stickers on real animal photos: a pug with a network issue, a goat who wants to know who you are, a buffalo on its way into the water. Free, with no watermark.",
           "packs": {"desi-memes": ["Everyday desi memes", "Aayein, phir se bol, dimaag ka dahi: replies you already use."], "office-memes": ["Office and exam memes", "For the manager, the Monday call and the syllabus you'll start tomorrow."], "yaari-memes": ["Yaari dosti memes", "For the friend who still owes everyone a party."]},
           "own": "Make one of your own gang", "own_p": "Turn a friend's photo into a sticker with the <a href=\"{BASE}whatsapp-sticker-maker/\">online sticker maker</a> and add your voice with the <a href=\"{BASE}sound-stickers/\">sound sticker guide</a>. More to send: <a href=\"{BASE}stickers/funny/\">funny stickers in English</a> and <a href=\"{BASE}stickers/#hindi\">Hindi stickers</a>.",
           "faq": [("Do these use film scenes or celebrities?", "No. The photos are of animals, in the public domain or under CC0, and the captions are everyday Hinglish. You can send and share them freely."),
                   ("How do I send them with sound?", "Save the picture and the sound under a sticker. In WhatsApp choose Create sticker, pick the picture, tap the sound button, choose File and pick the sound. With Send alone the sticker arrives silent, because WhatsApp takes no sound from a website."),
                   ("Is there a pack I can add in one go?", "{APP}")],
           "card": ["Sir, network issue hai · 35 with sound", "Desi meme stickers for WhatsApp"]},
    "hi": {"path": "hi/desi-meme-stickers/", "name": "देसी मीम स्टिकर", "crumb": "देसी मीम", "title": "WhatsApp के लिए देसी मीम स्टिकर, आवाज़ के साथ: 35 मुफ़्त",
           "desc": "WhatsApp के लिए 35 देसी मीम स्टिकर, हर एक की अपनी आवाज़: Sir network issue hai, गई भैंस पानी में, पार्टी कब देगा। मुफ़्त, बिना वॉटरमार्क।",
           "h1": "WhatsApp के देसी मीम स्टिकर, आवाज़ के साथ", "lead": "<strong>सुनने के लिए स्टिकर दबाइए, फिर भेजिए</strong>असली जानवरों की फ़ोटो पर 35 हिंग्लिश स्टिकर: नेटवर्क इश्यू वाला पग, \"कौन है तू\" पूछता बकरा और पानी में जाती भैंस। मुफ़्त और बिना वॉटरमार्क।",
           "packs": {"desi-memes": ["रोज़ के देसी मीम", "आएँ, फिर से बोल, दिमाग़ का दही: वही जवाब जो आप रोज़ देते हैं।"], "office-memes": ["ऑफ़िस और पढ़ाई वाले मीम", "मैनेजर, सोमवार की मीटिंग और \"कल से पढ़ूँगा\" के लिए।"], "yaari-memes": ["यारी दोस्ती वाले मीम", "उस दोस्त के लिए जिसकी पार्टी अब तक बाक़ी है।"]},
           "own": "अपनी मंडली का स्टिकर बनाइए", "own_p": "दोस्त की फ़ोटो से <a href=\"{BASE}hi/whatsapp-sticker-maker/\">ऑनलाइन स्टिकर मेकर</a> में स्टिकर बनाइए और <a href=\"{GUIDE}\">साउंड स्टिकर गाइड</a> से उसमें अपनी आवाज़ डालिए।",
           "faq": [("क्या इनमें फ़िल्मों के सीन या सेलिब्रिटी हैं?", "नहीं। फ़ोटो जानवरों की हैं, पब्लिक डोमेन या CC0 की, और लिखी बातें रोज़ की हिंग्लिश हैं। इन्हें बेझिझक भेजिए और शेयर कीजिए।"),
                   ("आवाज़ के साथ कैसे भेजें?", "स्टिकर के नीचे से तस्वीर और आवाज़ सेव कीजिए। WhatsApp में Create sticker खोलिए, तस्वीर चुनिए, साउंड बटन दबाइए और फ़ाइल चुनिए। सिर्फ़ \"भेजें\" दबाने पर स्टिकर बिना आवाज़ के जाता है, क्योंकि WhatsApp वेबसाइट से आवाज़ नहीं लेता।"),
                   ("क्या पूरा पैक एक साथ जोड़ सकते हैं?", "{APP}")],
           "card": ["Sir, network issue hai · 35 आवाज़ वाले", "WhatsApp के देसी मीम स्टिकर"]},
}

# ---- good morning and good night ----
NIGHT = ["so-jaa", "aaj-nahi-yaar", "raat-bhar-jaaga", "neend"]
DRAWN = {"en": (["good-morning-sun", "good-morning-coffee", "good-morning-cat", "good-morning-sunflower"], ["good-night-moon", "good-night-cat", "good-night-stars", "good-night-emoji"]),
         "hi": (["good-morning-sun", "good-morning-coffee", "chai"], ["shubh-ratri", "good-night-moon", "good-night-cat"]), "es": (["buenos-dias"], ["buenas-noches"]), "pt": (["bom-dia"], ["boa-noite"]), "id": ([], [])}
MORNING = {
    "en": {"path": "stickers/good-morning/", "name": "Good morning and good night stickers", "crumb": "Good morning", "title": "Good Morning & Good Night Stickers for WhatsApp, Free",
           "desc": "Good morning and good night stickers for WhatsApp: a rooster, sleepy cats, coffee and moons. Tap and send, free, with no app and no watermark.",
           "h1": "Good morning and good night stickers for WhatsApp", "lead": "<strong>Tap Send and choose WhatsApp</strong>Funny photo stickers and drawn ones for the first and the last message of the day. They arrive as real stickers, with nothing to install.",
           "day": "Good morning stickers", "day_p": "From wide awake to not at all.", "night": "Good night stickers", "night_p": "For the family group at ten, and the friend online at three.",
           "tip": "One tap every morning", "tip_p": "Send your favourite to yourself once, tap it in the chat and add it to favourites. From then on it is behind the star in your sticker tray. Have too many already? The free <a href=\"{BASE}download/\">Sticker Search app</a> finds any sticker you've ever sent or received when you type <strong>good morning</strong>.",
           "faq": [("Are these good morning stickers free?", "Yes, with no watermark and no sign-up. Send them, save them and share them as you like."), ("How do I send one every day without looking for it?", "Add it to favourites in WhatsApp: tap the sticker in a chat and choose Add to Favourites. It stays in the star tab of your sticker tray.")],
           "card": ["Rooster · coffee · sleepy cats", "Good morning and good night stickers"]},
    "hi": {"path": "hi/good-morning-stickers/", "name": "गुड मॉर्निंग स्टिकर", "crumb": "गुड मॉर्निंग", "title": "गुड मॉर्निंग और शुभ रात्रि स्टिकर WhatsApp के लिए, मुफ़्त",
           "desc": "WhatsApp के लिए गुड मॉर्निंग, सुप्रभात और शुभ रात्रि स्टिकर: मुर्गा, चाय, नींद में बिल्लियाँ। दबाइए और भेजिए, मुफ़्त, बिना ऐप और बिना वॉटरमार्क।",
           "h1": "गुड मॉर्निंग और शुभ रात्रि स्टिकर", "lead": "<strong>भेजें दबाइए और WhatsApp चुनिए</strong>दिन के पहले और आख़िरी मैसेज के लिए मज़ेदार फ़ोटो वाले और बनाए हुए स्टिकर। ये असली स्टिकर बनकर पहुँचते हैं, कुछ इंस्टॉल नहीं करना।",
           "day": "गुड मॉर्निंग स्टिकर", "day_p": "पूरी तरह जागे हुए से लेकर बिल्कुल नहीं तक।", "night": "शुभ रात्रि स्टिकर", "night_p": "फ़ैमिली ग्रुप के लिए, और रात तीन बजे ऑनलाइन दोस्त के लिए।",
           "tip": "हर सुबह बस एक टैप", "tip_p": "अपना पसंदीदा स्टिकर एक बार ख़ुद को भेजिए, चैट में उसे दबाइए और फ़ेवरेट में जोड़िए। फिर वह स्टिकर ट्रे में स्टार के पीछे रहेगा। स्टिकर बहुत हो गए हैं? मुफ़्त <a href=\"{BASE}download/\">Sticker Search ऐप</a> में <strong>good morning</strong> लिखिए और सारे सामने।",
           "faq": [("क्या ये स्टिकर मुफ़्त हैं?", "हाँ, बिना वॉटरमार्क और बिना साइन-अप। भेजिए, सेव कीजिए, शेयर कीजिए।"), ("रोज़ भेजने के लिए बार-बार ढूँढना न पड़े, इसके लिए क्या करें?", "WhatsApp में स्टिकर को दबाकर Add to Favourites चुनिए। वह स्टिकर ट्रे के स्टार वाले टैब में रहेगा।")],
           "card": ["सुप्रभात · चाय · शुभ रात्रि", "गुड मॉर्निंग स्टिकर WhatsApp के लिए"]},
    "es": {"path": "es/stickers-buenos-dias/", "name": "Stickers de buenos días", "crumb": "Buenos días", "title": "Stickers de buenos días y buenas noches para WhatsApp",
           "desc": "Stickers de buenos días y buenas noches para WhatsApp: el gallo, el gato con sueño, el cachorro que pide café. Toca y envía, gratis, sin app y sin marca de agua.",
           "h1": "Stickers de buenos días y buenas noches", "lead": "<strong>Toca Enviar y elige WhatsApp</strong>Stickers divertidos con fotos de animales para el primer y el último mensaje del día. Llegan como stickers de verdad y no hay que instalar nada.",
           "day": "Stickers de buenos días", "day_p": "Desde muy despierto hasta para nada.", "night": "Stickers de buenas noches", "night_p": "Para el grupo de la familia y para quien sigue en línea a las tres.",
           "tip": "Cada mañana, a un toque", "tip_p": "Envíate una vez tu favorito, tócalo en el chat y añádelo a favoritos: se queda detrás de la estrella en el panel de stickers. ¿Ya tienes demasiados? La app gratuita <a href=\"{BASE}download/\">Sticker Search</a> para Android encuentra cualquier sticker que hayas enviado o recibido por lo que pone o lo que se ve.",
           "faq": [("¿Son gratis?", "Sí, sin marca de agua y sin registro. Envíalos, guárdalos y compártelos."), ("¿Cómo los tengo siempre a mano?", "Toca el sticker en el chat y elige Añadir a favoritos. Se queda en la pestaña de la estrella de tu panel de stickers.")],
           "card": ["El gallo · el café · el gato con sueño", "Stickers de buenos días para WhatsApp"]},
    "pt": {"path": "pt/figurinhas-bom-dia/", "name": "Figurinhas de bom dia", "crumb": "Bom dia", "title": "Figurinhas de bom dia e boa noite para WhatsApp, grátis",
           "desc": "Figurinhas de bom dia e boa noite para WhatsApp: o galo, o gato com sono, o pug que quer café. Toque e envie, grátis, sem app e sem marca d'água.",
           "h1": "Figurinhas de bom dia e boa noite", "lead": "<strong>Toque em Enviar e escolha o WhatsApp</strong>Figurinhas divertidas com fotos de animais para a primeira e a última mensagem do dia. Chegam como figurinhas de verdade, sem instalar nada.",
           "day": "Figurinhas de bom dia", "day_p": "De muito acordado a nem um pouco.", "night": "Figurinhas de boa noite", "night_p": "Para o grupo da família e para quem ainda está online às três.",
           "tip": "Toda manhã, com um toque", "tip_p": "Mande a sua favorita para você mesmo uma vez, toque nela na conversa e adicione aos favoritos: ela fica atrás da estrela nas suas figurinhas. Já tem figurinha demais? O app gratuito <a href=\"{BASE}download/\">Sticker Search</a> para Android encontra qualquer uma que você já mandou ou recebeu pelo que está escrito ou pelo que aparece nela.",
           "faq": [("São grátis?", "Sim, sem marca d'água e sem cadastro. Envie, salve e compartilhe."), ("Como deixo sempre à mão?", "Toque na figurinha na conversa e escolha Adicionar aos favoritos. Ela fica na aba da estrela.")],
           "card": ["O galo · o café · o gato com sono", "Figurinhas de bom dia para WhatsApp"]},
    "id": {"path": "id/stiker-selamat-pagi/", "name": "Stiker selamat pagi", "crumb": "Selamat pagi", "title": "Stiker WA Selamat Pagi dan Selamat Malam, Gratis",
           "desc": "Stiker WA selamat pagi dan selamat malam yang lucu: ayam jago, kucing mengantuk, pug cari kopi. Tekan lalu kirim, gratis, tanpa aplikasi dan tanpa watermark.",
           "h1": "Stiker WA selamat pagi dan selamat malam", "lead": "<strong>Tekan Kirim lalu pilih WhatsApp</strong>Stiker foto hewan yang lucu untuk pesan pertama dan terakhir hari ini. Sampai sebagai stiker asli, tanpa memasang apa pun.",
           "day": "Stiker selamat pagi", "day_p": "Dari yang segar sampai yang belum bangun.", "night": "Stiker selamat malam", "night_p": "Buat grup keluarga, dan buat teman yang masih online jam tiga.",
           "tip": "Setiap pagi, sekali tekan", "tip_p": "Kirim stiker favoritmu ke dirimu sendiri sekali, tekan di chat, lalu tambahkan ke favorit. Setelah itu selalu ada di balik bintang di panel stiker. Stikermu sudah terlalu banyak? Aplikasi gratis <a href=\"{BASE}download/\">Sticker Search</a> untuk Android mencari stiker mana pun dari tulisannya atau gambarnya.",
           "faq": [("Apakah gratis?", "Ya, tanpa watermark dan tanpa daftar. Bebas dikirim, disimpan, dan dibagikan."), ("Bagaimana supaya selalu mudah ditemukan?", "Tekan stikernya di chat dan pilih Tambahkan ke Favorit. Stiker itu ada di tab bintang.")],
           "card": ["Ayam jago · kopi · kucing mengantuk", "Stiker WA selamat pagi"]},
}
# Arabic had no page with a Send button until now.
SEND_AR = {"send": "إرسال", "save": "حفظ", "failed": "لم ينجح ذلك. استخدم الحفظ بدلًا منه."}
assert all(set(v) == set(FUNNY["en"]) for v in FUNNY.values()) and all(set(v) == set(DAY["en"]) for v in DAY.values())
