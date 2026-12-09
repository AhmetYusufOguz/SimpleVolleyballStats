## Profesyonel Veri Sistemi (Data Volley Sembolleri)

Standart kod dizilimi: `[Takım] [Oyuncu No] [Aksiyon] [Vuruş Tipi] [Bölge] [Kalite]`
Bu sistemde klavye veya arayüz üzerinden hızlı veri girmek için her kalite derecesine bir sembol atanmıştır. Toplamda 6 ana değerlendirme kriteri vardır:

- `#` : Mükemmel (Sayı getiren veya en ideal durum)
- `+` : Pozitif (İyi durum, avantajlı)
- `!` : Nötr / Taktiksel (Ne iyi ne kötü, oyun devam ediyor)
- `-` : Negatif (Kötü durum, avantaj rakibe geçti)
- `/` : Çok Kötü / Karşıya Geçen Top (Overpass)
- `=` : Hata (Doğrudan sayı kaybedildi)

### 1. Karşılama / Manşet (R - Reception)

Manşet aksiyonunda vuruş tipi, genellikle **karşılanan servisin türünü** belirtmek için kullanılır.

- **Vuruş Tipleri:**
  - `H` (Float): Ayakları yere basarak atılan planda servisi karşılama.
  - `M` (Jump-Float): Sıçrayarak atılan planda servisi karşılama.
  - `Q` (Jump): Sıçrayarak atılan sert/smaç servisi karşılama.
- **Kalite:**
  - `Hata (=)`: Servisten doğrudan sayı yenmesi (Ace).
  - `Karşıya Geçen Top (/)`: Manşetin doğrudan rakip sahaya gitmesi (Overpass).
  - `Negatif (-)`: Topun çok zor çıkarılması, pasörün 3 metre çizgisi dışından pas atmak zorunda kalması.
  - `Nötr (!)`: Pasörün yerinden çıkması ancak hâlâ 2 farklı hücumcuya pas verebilmesi (genelde "C Manşet" denir).
  - `Pozitif (+)`: Pasörün oldukça rahat olması ve en az 3 hücumcu opsiyonunu kullanabilmesi ("B Manşet").
  - `Mükemmel (#)`: Topun pasörün tam kafasına (ideal bölgeye) gitmesi, tüm hücum opsiyonlarının (ortadan hücum dahil) mükemmel işleyebilmesi ("A Manşet").

### 2. Servis (S - Serve)

Servis aksiyonunda vuruş tipi, atılan **servisin türünü** belirtir.

- **Vuruş Tipleri:**
  - `H` (Float): Ayakları yere basarak atılan, havada dalgalanan planda servis.
  - `M` (Jump-Float): Sıçrayarak atılan planda servis.
  - `Q` (Jump): Sıçrayarak vurulan sert smaç servis.
- **Kalite:**
  - `Hata (=)`: Servisin fileye takılması veya dışarı atılması.
  - `Negatif (-)`: Çok kolay bir servis atılması, rakibin mükemmel manşet alması.
  - `Nötr (!)`: Servisin rakibi biraz zorlaması ama oyun kurmalarına tam engel olamaması.
  - `Pozitif (+)`: Rakip pasörü ağdan uzaklaştıran ve rakibin hücum opsiyonlarını kısıtlayan servis.
  - `Mükemmel (#)`: Doğrudan sayı olan servis (Ace).

### 3. Hücum / Smaç (A - Attack)

Hücumda vuruş tipi, vurulan **pasın temposunu (hızını ve yüksekliğini)** ifade eder.

- **Vuruş Tipleri:**
  - `H` (High): Yüksek top (genellikle 4 veya 2 numaraya atılan standart pas).
  - `M` (Medium): Orta yükseklikte top (hızlandırılmış köşe pası).
  - `Q` (Quick): Kısa top (orta oyuncunun oynadığı çok hızlı hücum).
  - `T` (Shoot): Kurşun pas (anten hizasına atılan yatay ve hızlı top).
  - `U` (Super): Çok hızlı, fileye yakın oynanan süper kısa paslar.
- **Kalite:**
  - `Hata (=)`: Topun fileye takılması veya anten/saha dışına atılması.
  - `Bloklandı (/)`: Hücumun rakip blok tarafından kesilip doğrudan sayıya dönüşmesi.
  - `Negatif (-)`: Rakibin çok kolay savunup kendi hücumunu rahatça organize ettiği yavaş/zayıf hücum.
  - `Nötr (!)`: Hücumun rakip bloktan sekip kendi sahamızda kalması (yeniden hücum şansı).
  - `Pozitif (+)`: Sayı olmayan ama rakibi çok zor bir savunmaya iten, rakibin etkili hücum yapmasını engelleyen smaç.
  - `Mükemmel (#)`: Doğrudan sayı olan hücum (Kill).

### 4. Savunma (D - Dig)

Savunmada vuruş tipi, genellikle **çıkarılan hücumun temposunu** veya **özel savunma türünü** belirtir.

- **Vuruş Tipleri:**
  - `H, M, Q vb.`: (Rakibin vurduğu hücum temposu ile aynı harf girilir).
  - `T` (Tip): Rakibin bıraktığı plaseyi (yumuşak vuruşu) çıkarma.
  - `C` (Cover): Dublaj (kendi hücumcusu bloklandığında o topu çıkarma).
- **Kalite:**
  - `Hata (=)`: Gelen smacın çıkarılamaması, topun yere düşmesi.
  - `Karşıya Geçen Top (/)`: Savunulan topun rakip sahaya hediye edilmesi (Free ball).
  - `Negatif (-)`: Topun havaya dikilmesi ancak hücum organize edilememesi.
  - `Pozitif (+)`: Zor bir smacın çıkarılarak etkili bir karşı hücum (counter-attack) fırsatı yaratılması.
  - `Mükemmel (#)`: İmkansız denilebilecek bir topun çıkarılarak pasöre mükemmel şekilde ulaştırılması.

### 5. Pas (E - Set)

Pasın vuruş tipi, tıpkı hücumdaki gibi **oynatılan tempoyu** belirtir.

- **Vuruş Tipleri:**
  - `H` (High), `M` (Medium), `Q` (Quick), `T` (Shoot). (Hücum harfleriyle birebir aynıdır).
- **Kalite:**
  - `Hata (=)`: Taşıma, çift vuruş veya doğrudan hatalı pas.
  - `Negatif (-)`: Hücumcuyu blok karşısında çok kötü bir pozisyonda bırakan pas.
  - `Pozitif (+)`: Hücumcuya blok karşısında avantaj sağlayan rahat pas.
  - `Mükemmel (#)`: Hücumcuyu bloksuz bırakan veya çok net sayı şansı veren kusursuz pas.

### 6. Blok (B - Block)

Blokta vuruş tipi, **karşılanan hücumun temposunu** belirtir.

- **Vuruş Tipleri:**
  - `H` (High), `M` (Medium), `Q` (Quick) vb. (Hücum harfleriyle aynıdır).
- **Kalite:**
  - `Hata (=)`: Fileye temas etme veya rakip sahaya geçme ihlali.
  - `Negatif (-)`: Rakibin bloktan faydalanarak (Block-out) sayı alması.
  - `Nötr (!)`: Topun bloktan sekerek oyunun devam etmesi (Soft block / Rebound).
  - `Pozitif (+)`: Topun bloktan rakip sahaya sekip onları zor durumda bırakması.
  - `Mükemmel (#)`: Doğrudan blokla sayı alınması (Stuff block).

## Özel Durumlar ve Takım Aksiyonları (Bireysel Olmayan Durumlar)

Data Volley gibi sistemlerde doğrudan bir oyuncuya yazılamayan olaylar (pozisyon hatası, kırmızı kart, mola vb.) için "Takım Kodları" (oyuncu numarası yerine `$$` veya `00`) ve özel sistem komutları kullanılır.

### 1. Takım Hataları ve Cezalar

Bireysel bir oyuncuya değil, takımın geneline yazılan kural ihlalleri ve kartlardır. Sonuç doğrudan rakibe sayı (`=`) olarak yansır.

- **Takım Hatası (\*$$E= veya a$$E=):** Pozisyon hatası, rotasyon hatası veya hatalı değişiklik gibi (Error) durumlar.
- **Ceza / Kart (\*$$P= veya a$$P=):** Kırmızı kart veya gecikme cezası gibi rakibe doğrudan sayı kazandıran disiplin cezaları (Penalty).

### 2. Molalar (Time-outs)

Standart 6 karakterlik aksiyon diziliminden bağımsız, kısa formatta kaydedilir.

- **Ev Sahibi Mola (\*T):** Ev sahibi (Home) takımın kullandığı mola.
- **Deplasman Mola (aT):** Deplasman (Away) takımının kullandığı mola.

### 3. Oyuncu Değişiklikleri (Substitutions)

Sahadaki rotasyon takibinin bozulmaması için `c` (change) harfi ile sisteme işlenir.

- **Değişiklik İşlemi (\*c[Çıkan]:[Giren] veya ac[Çıkan]:[Giren]):** Örneğin `*c07:11` kodu, ev sahibi takımda 07 numaralı oyuncunun oyundan çıktığını ve yerine 11 numaralı oyuncunun girdiğini ifade eder.

### 4. Set ve Maç Akışı (Meta Veriler)

Maçın zaman tünelini (timeline) doğru oluşturmak ve aksiyonları doğru setlere bağlamak için kullanılır.

- **Set Başlangıcı (**1set):** 1. setin başladığını belirtir (diğer setler için **2set, \*\*3set şeklinde devam eder).
- **Set Bitişi (**1rst):\*\* 1. setin sonucunun (result) alındığını ve setin bittiğini işaretler.
