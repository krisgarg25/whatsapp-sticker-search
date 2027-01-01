"""The captions of the website's photo stickers, in each language's own words. Drawn by web_memes.py, laid out by build_site.py."""
from season_words import PHOTO

# photo: what is on it is in memes.json. A line break is "/".
FUNNY = {
    "en": {"aayein": "WAIT, WHAT?!", "kaun-hai-tu": "WHO ARE YOU?", "dekh-lunga": "I'M WATCHING/YOU", "nahiii": "NOOOOO!", "phir-se-bol": "SAY THAT AGAIN", "main-chala": "OKAY, BYE.", "dimaag-ka-dahi": "BRAIN/NOT FOUND",
           "mujhe-kya": "AND?/SO WHAT?", "monday": "MONDAY?!", "kaam-chal-raha": "HARD/AT WORK", "neend": "5 MORE/MINUTES", "uth-jaa": "WAKE UP!", "so-jaa": "GO TO SLEEP", "kitna-bolta-hai": "SO MUCH/TALKING",
           "diet-kal-se": "DIET TOMORROW", "hum-dost-the": "WE WERE/FRIENDS!", "party-kab-dega": "PARTY/WHEN?", "thand": "SO COLD", "jaan-hai-tu": "LOVE YOU", "soch-le": "THINK TWICE"},
    "es": {"aayein": "¿¿QUÉEE??", "kaun-hai-tu": "¿Y TÚ/QUIÉN ERES?", "dekh-lunga": "YA VERÁS...", "nahiii": "¡NOOOOO!", "phir-se-bol": "REPITE ESO", "main-chala": "BUENO,/YO ME VOY", "dimaag-ka-dahi": "NO ENTIENDO/NADA",
           "mujhe-kya": "¿Y A MÍ QUÉ?", "monday": "¿¿LUNES??", "kaam-chal-raha": "TRABAJANDO/DURO", "neend": "5 MINUTITOS/MÁS", "uth-jaa": "¡DESPIERTA!", "so-jaa": "YA DUÉRMETE", "kitna-bolta-hai": "CUÁNTO/HABLAS",
           "diet-kal-se": "LA DIETA,/MAÑANA", "hum-dost-the": "¡ÉRAMOS/AMIGOS!", "party-kab-dega": "¿Y LA/FIESTA?", "thand": "QUÉ FRÍO", "jaan-hai-tu": "TE QUIERO", "soch-le": "PIÉNSALO..."},
    "pt": {"aayein": "OI?!", "kaun-hai-tu": "QUEM É VOCÊ?", "dekh-lunga": "TÔ DE OLHO/EM VOCÊ", "nahiii": "NÃÃÃÃO!", "phir-se-bol": "REPETE AÍ", "main-chala": "FUI!", "dimaag-ka-dahi": "NÃO ENTENDI/NADA",
           "mujhe-kya": "E EU/COM ISSO?", "monday": "SEGUNDA?!", "kaam-chal-raha": "TRABALHANDO/MUITO", "neend": "SÓ MAIS/5 MINUTINHOS", "uth-jaa": "ACORDA!", "so-jaa": "VAI DORMIR", "kitna-bolta-hai": "FALA/DEMAIS, HEIN",
           "diet-kal-se": "DIETA SÓ/SEGUNDA", "hum-dost-the": "A GENTE/ERA AMIGO!", "party-kab-dega": "CADÊ/A FESTA?", "thand": "QUE FRIO", "jaan-hai-tu": "TE AMO", "soch-le": "PENSA BEM..."},
    "id": {"aayein": "HAH?!", "kaun-hai-tu": "KAMU SIAPA?", "dekh-lunga": "AWAS KAMU YA", "nahiii": "TIDAAAK!", "phir-se-bol": "COBA ULANGI", "main-chala": "AKU PERGI/DULU", "dimaag-ka-dahi": "PUSING AKU",
           "mujhe-kya": "TERUS AKU/HARUS GIMANA?", "monday": "SENIN?!", "kaam-chal-raha": "LAGI KERJA/NIH", "neend": "5 MENIT/LAGI...", "uth-jaa": "BANGUN!", "so-jaa": "TIDUR SANA", "kitna-bolta-hai": "BERISIK/BANGET",
           "diet-kal-se": "DIET MULAI/BESOK", "hum-dost-the": "KITA KAN/TEMAN!", "party-kab-dega": "KAPAN/TRAKTIR?", "thand": "DINGIN BANGET", "jaan-hai-tu": "SAYANG KAMU", "soch-le": "PIKIR DULU..."},
    "ar": {"aayein": "نعم؟!", "kaun-hai-tu": "مين أنت؟", "dekh-lunga": "حسابك عندي", "nahiii": "لاااااا!", "phir-se-bol": "عيد كلامك", "main-chala": "أنا ماشي", "dimaag-ka-dahi": "ما فهمت شي",
           "mujhe-kya": "وأنا مالي؟", "monday": "دوام؟!", "kaam-chal-raha": "مشغول جدًا", "neend": "خمس دقايق بس", "uth-jaa": "اصحى!", "so-jaa": "روح نام", "kitna-bolta-hai": "كلامك كثير",
           "diet-kal-se": "الرجيم من بكرا", "hum-dost-the": "كنا أصحاب!", "party-kab-dega": "وين العزومة؟", "thand": "بردان", "jaan-hai-tu": "بحبك", "soch-le": "فكّر فيها..."},
}
YEAR = {
    "en": {"gang": "LET'S GO,/2027!", "aaj-nahi-yaar": "WAKE ME UP/IN 2027", "jaan-hai-tu": "HAPPY NEW YEAR,/LOVE", "diet-kal-se": "DIET STARTS/IN 2027"},
    "hi": {"gang": "CHALO GANG,/2027!", "aaj-nahi-yaar": "2027 MEIN/UTHANA", "jaan-hai-tu": "नया साल/मुबारक, जान", "diet-kal-se": "DIET/2027 SE"},
    "es": {"gang": "¡VAMOS,/2027!", "aaj-nahi-yaar": "DESPIÉRTENME/EN 2027", "jaan-hai-tu": "FELIZ AÑO,/AMOR", "diet-kal-se": "LA DIETA,/EN 2027"},
    "pt": {"gang": "BORA,/2027!", "aaj-nahi-yaar": "ME ACORDA/EM 2027", "jaan-hai-tu": "FELIZ ANO NOVO,/AMOR", "diet-kal-se": "DIETA SÓ/EM 2027"},
    "id": {"gang": "AYO,/2027!", "aaj-nahi-yaar": "BANGUNKAN AKU/DI 2027", "jaan-hai-tu": "TAHUN BARU,/SAYANG", "diet-kal-se": "DIET MULAI/2027"},
}
DAY = {
    "en": {"uth-jaa": "GOOD MORNING!", "gang": "MORNING, GANG!", "party-kab-dega": "MORNING!/COFFEE?", "nahiii": "MORNING...", "kaun-hai-tu": "MORNING?/ALREADY?", "jaan-hai-tu": "GOOD MORNING,/LOVE",
           "so-jaa": "GOOD NIGHT", "aaj-nahi-yaar": "SLEEP TIGHT", "raat-bhar-jaaga": "STILL AWAKE", "neend": "SWEET DREAMS"},
    "hi": {"uth-jaa": "सुप्रभात!", "gang": "GOOD MORNING/GANG!", "party-kab-dega": "GOOD MORNING!/CHAI?", "nahiii": "सुबह हो गई?!", "kaun-hai-tu": "GOOD MORNING/JI", "jaan-hai-tu": "GOOD MORNING,/JAAN",
           "so-jaa": "शुभ रात्रि", "aaj-nahi-yaar": "SO JAO SAB", "raat-bhar-jaaga": "NEEND NAHI/AA RAHI", "neend": "MEETHE SAPNE"},
    "es": {"uth-jaa": "¡BUENOS DÍAS!", "gang": "¡BUENOS DÍAS,/GRUPO!", "party-kab-dega": "BUENOS DÍAS,/¿Y EL CAFÉ?", "nahiii": "BUENOS DÍAS.../QUÉ SUEÑO", "kaun-hai-tu": "¿YA ES/DE DÍA?", "jaan-hai-tu": "BUENOS DÍAS,/AMOR",
           "so-jaa": "BUENAS NOCHES", "aaj-nahi-yaar": "QUE/DESCANSES", "raat-bhar-jaaga": "SIN PODER/DORMIR", "neend": "DULCES SUEÑOS"},
    "pt": {"uth-jaa": "BOM DIA!", "gang": "BOM DIA,/GRUPO!", "party-kab-dega": "BOM DIA!/CADÊ O CAFÉ?", "nahiii": "BOM DIA.../QUE SONO", "kaun-hai-tu": "JÁ É/DE MANHÃ?", "jaan-hai-tu": "BOM DIA,/AMOR",
           "so-jaa": "BOA NOITE", "aaj-nahi-yaar": "DURMA BEM", "raat-bhar-jaaga": "SEM SONO", "neend": "BONS SONHOS"},
    "id": {"uth-jaa": "SELAMAT PAGI!", "gang": "PAGI,/SEMUANYA!", "party-kab-dega": "PAGI!/MANA KOPI?", "nahiii": "PAGI.../NGANTUK", "kaun-hai-tu": "SUDAH PAGI?", "jaan-hai-tu": "PAGI,/SAYANG",
           "so-jaa": "SELAMAT/MALAM", "aaj-nahi-yaar": "TIDUR/NYENYAK", "raat-bhar-jaaga": "BELUM/NGANTUK", "neend": "MIMPI INDAH"},
}
SETS = {"": FUNNY, "2027-": YEAR, "day-": DAY, **{f"{season}-": langs for season, langs in PHOTO.items()}}
