# Raport AI Fitness Coach

## 1. Modificări

### Catalog exerciții

- Catalogul se poate inspecta la cerere și raportează starea/numărul prin health; lipsa catalogului nu oprește pornirea, iar generarea antrenamentului răspunde cu mesaj localizat.
- Testele folosesc catalogul sintetic din `backend/src/test/resources/exercise-catalog-test/`. README-ul indică structura, `EXERCISES_PATH` și sursa locală documentată în NOTICE, fără a inventa un URL.

### Ținte nutriționale și planuri

- Câmpuri noi opționale de profil: greutate-țintă, săptămâni, body-fat introdus manual, sarcină/alăptare, afecțiune medicală, istoric de tulburare alimentară și alergii. Coloanele noi sunt nullable sau au default `false`; constructorul DTO anterior este păstrat pentru compatibilitate.
- `NutritionTargetService` calculează Mifflin–St Jeor sau Katch–McArdle când există o valoare introdusă manual, TDEE, ținta de calorii și macro-urile. Ollama nu face aritmetică sau selecția valorilor nutriționale.
- Generarea se blochează pentru condițiile de siguranță, obiective incompatibile și ritmuri nerealiste. Filtrarea alimentelor primește restricțiile și alergiile, iar validatorul emite probleme cu cod/severitate/mesaj și blochează planul când totalul caloric depășește abaterea admisă.
- Android oferă câmpuri pentru greutatea-țintă/termen și întrebări de siguranță, afișează țintele de calorii/macronutrienți, avertismentele și ecranul de oprire. Textele menționează că rezultatul nu este sfat medical.
- Fișiere relevante: `backend/src/main/java/ro/aifitness/coach/service/NutritionTargetService.java`, `NutritionPlanValidator.java`, `FitnessPlanServiceImpl.java`, `ProfileDto.java`, `ProfileEntity.java`, `ProfileServiceImpl.java`, `PlanResponseDto.java`; Android: `ProfileActivity.java`, `PlanActivity.java`.

### Body-fat, ACE și ruleta

- Fotografia returnează low/high interval și clasificările ACE intersectate, nu un procent punctual vizibil în aplicație. Modelul trebuie să suporte vision; imaginea este transmisă temporar la instanța Ollama configurată.
- Endpoint nou autentificat `POST /api/body-composition/navy`: primește măsurile în centimetri, validează rapoartele și returnează un interval de ±3 puncte cu clase ACE. Pentru femei este necesară măsura șoldurilor.
- Android permite alegerea între ruletă (recomandat) și fotografie (experimental), cere consimțământ/confidențialitate înaintea transmiterii fotografiei și afișează clasificarea, fără punct estimat.
- Fișiere relevante: `BodyCompositionController.java`, `BodyCompositionServiceImpl.java`, `NavyBodyFatService.java`, `NavyMeasurementRequest.java`, `BodyCompositionEstimateDto.java`, `MainActivity.java`, `CameraAnalysisClient.java`.

### Benchmark

- Am adăugat `backend/benchmark_runner.py` și șase cazuri în `backend/data/benchmark_scenarios.csv`. Runnerul citește cele 20 de profile originale fără să le modifice, deschide `foods.sqlite` read-only și scrie CSV plus rezumat în `backend/data/benchmark_results/`.
- Rularea executată a inclus 26 profile/scenarii × 4 configurații, 104 rânduri. Modelul a fost „Ollama fals”. Rezumatul generat se află în `backend/data/benchmark_results/summary.md`.
- Valorile sunt doar un exercițiu determinist al harness-ului, **nu** performanța Ollama reală și nici o comparație end-to-end a serviciilor Spring. Metricile pentru meniuri single-food sunt simplificate; abaterile mari de proteine indică această limitare. Opțiunea `--real-ollama` există, dar nu a fost rulată.

### Securitate și CI

- OAuth Google folosește un cod temporar de unică folosință, cu expirare și schimb la `POST /api/auth/exchange`; LoginActivity schimbă codul pe JWT. Profilul `prod` respinge secretul JWT lipsă/implicit/slab.
- HTTP este activ doar în manifestul debug. Default Android este `10.0.2.2`; setarea locală din `android-app/local.properties` nu a fost modificată.
- Am adăugat `.github/workflows/ci.yml` pentru JDK 21 la backend, JDK 17 la Android și platforma Android 36.

## 2. Verificări

- Backend: Maven 3.9.16, `mvn -q test`; **15 teste, 0 eșecuri, 0 erori**. Include teste pentru catalog, ținte, blocări, pragurile validatorului, formula Navy, OAuth și fluxurile HTTP. Testele Spring au folosit URL-uri `jdbc:h2:mem:...`.
- Android: `gradlew.bat testDebugUnitTest assembleDebug`; BUILD SUCCESSFUL.
- Benchmark fals: `python benchmark_runner.py`; 26 intrări, 104 rânduri; SQLite a fost deschis cu `mode=ro`.
- `backend/data/coach.mv.db` SHA-256 înainte: `8DE8A71601E9F6CA2342B5589C5A4C6F0BA6C0F9DE3140B47F9593CF6671ABB1`.
- SHA-256 după: `8DE8A71601E9F6CA2342B5589C5A4C6F0BA6C0F9DE3140B47F9593CF6671ABB1` — identic.
- `backend/data/foods.sqlite`, `benchmark_profiles.csv`, `coach.trace.db` și `.gitignore` nu au fost modificate. Nu am rulat comenzi Git.

## 3. Neverificat sau incomplet

- **NEVERIFICAT:** rularea pe JDK 21 (backend) și JDK 17 (Android). Mediul local are JDK 27; testele/buildurile locale au folosit acel JDK, deși Android compilează cu source/target Java 17.
- **NEVERIFICAT:** workflow-ul GitHub Actions pe un runner real. Fișierul YAML a fost creat, dar nu a fost executat în GitHub.
- **NEVERIFICAT:** autentificare Google reală, schimbul prin deep link pe dispozitiv, Ollama real (text/vision), endpointul Navy printr-o sesiune Android live și layout-ul pe emulator/telefon. Testele automate nu înlocuiesc inspecția vizuală.
- Parserul de vision cere strict JSON conform schemei Ollama; extragerea tolerantă pentru fence-uri Markdown sau text adițional din prompt nu este implementată.
- Benchmarkul fals nu a fost refăcut ca harness Java care să invoce direct implementările Spring. `--real-ollama` nu a fost rulat, iar rezultatele sintetice nu trebuie folosite ca rezultat academic despre calitatea unui model.
- Formatarea de lizibilitate pentru toate clasele dense nu a fost terminată. `FitnessPlanServiceImpl`, `SecurityConfig` și `SqliteFoodRepository` încă necesită o etapă separată de formatare și review. Unele DTO/servicii/profiluri au fost formate.
- Teste Android pentru logică pură nu au fost adăugate; fluxurile UI rămân testate doar prin compilare/unit test task-ul existent.
- Câmpul opțional `bodyFatPercentage` este acceptat de backend/profil pentru valoare cunoscută introdusă manual, dar Android nu are încă un câmp numeric pentru el. Rezultatul Navy rămâne interval/clasificare și nu este convertit într-un procent punctual pentru calculatorul Katch–McArdle.
- RAG semantic/hybrid nu a fost pornit: este opțional și condiționat de finalizarea/verificarea sarcinilor 1–7.

## 4. Observații inițiale

- Catalogul lipsă și dependența testului de datasetul local: confirmate; acum testele folosesc fixture sintetic.
- Caloriile bazate numai pe Mifflin și offset fix, lipsa țintelor macro/limitelor și validarea `safe()` doar pe cuvinte: confirmate; au fost adăugate calculator și validare, iar verificarea textului LLM a fost extinsă. Filtrarea dietelor/alergenilor rămâne lexicală și nu certifică siguranța produselor.
- Estimarea inițială cu procent punctual și afișare ca procent: confirmată; răspunsul/UI-ul actual folosesc intervale și clasificări ACE.
- Redirect-ul OAuth cu JWT în URI: confirmat; înlocuit cu cod de schimb.
- Default-ul HTTP 172.20.10.10 și cleartext global: confirmate în codul inițial; default-ul și manifestul au fost corectate.
- Benchmark fără runner: confirmat; există runnerul de mai sus, cu limitările descrise.

## 5. Decizii și riscuri

- Pragurile 1.200/1.500 kcal, 0,6 g/kg grăsimi și surplus de masă musculară sunt guardrail-uri configurate în proiect, nu prescripții medicale. Codul citează sursele generale pentru ritm gradual, formula Mifflin, proteine și adaptarea dinamică a greutății. Regula 7.700 kcal/kg rămâne o aproximație.
- Default-ul macro este 2,0 g proteină/kg, în limita benzii cerute. Când BMI este ridicat și utilizatorul furnizează compoziția corporală, baza este masa slabă. Clasificarea fotografică nu alimentează calculatorul.
- Pentru compatibilitate, câmpurile anterioare de profil/răspuns rămân; noile câmpuri JSON sunt adiționale. Nu am introdus embeddings sau dependențe noi.
- Body-fat trimite low/high interval către API, dar UI-ul arată numai categoriile intersectate, în acord cu cererea anterioară de clasificare și evitarea unei valori punctuale.

## 6. Pentru șef (Git)

Nu am aplicat nicio schimbare Git și nu am editat `.gitignore`. De revizuit înainte de commit:

- Foldere/file generate sau specifice mediului: `backend/.metadata/`, `.idea/`, `android-app/local.properties`, `android-app/.gradle/`, `android-app/build/`, `backend/target/`, rezultatele `backend/data/benchmark_results/`.
- Fișiere de date runtime sensibile/locale: `backend/data/coach.mv.db`, `backend/data/coach.trace.db`; păstrează `foods.sqlite` și `benchmark_profiles.csv` doar dacă proiectul le distribuie intenționat.
- `backend/src/main/java/ro/aifitness/coach/oracleJdk-27/` pare runtime JDK copiat în arbore; recomand eliminarea din index dacă este versionat și folosirea unui JDK instalat.

Linii candidate pentru `.gitignore` (de aplicat de responsabilul Git după review):

```gitignore
.idea/
**/.metadata/
**/target/
**/.gradle/
**/build/
**/local.properties
backend/data/coach.mv.db
backend/data/coach.trace.db
backend/data/benchmark_results/
backend/src/main/java/ro/aifitness/coach/oracleJdk-27/
```

## 7. Rulare locală

1. Pornește Ollama și descarcă modelul de text: `ollama pull llama3.1`. Pentru fotografie, instalează un model cu vision și setează `OLLAMA_VISION_MODEL`.
2. În `backend/`, configurează variabilele din `application.properties` când e necesar (`JWT_SECRET`, `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `FOODS_DB_PATH`) și pornește `mvn spring-boot:run` cu JDK 21.
3. În Android Studio, deschide `android-app/`. Emulatorul folosește implicit `http://10.0.2.2:8080`; pe telefon setează `fitness.apiBaseUrl=http://<IP-ul-PC-ului>:8080` în `android-app/local.properties`. HTTP este permis doar în debug.
4. Pentru Google OAuth, configurează `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` și URI-ul callback backend. Codul deep link este schimbat pe JWT de `/api/auth/exchange`.
5. Benchmark fals: din `backend/`, rulează `python benchmark_runner.py`. Pentru Ollama real: setează `OLLAMA_BASE_URL` și `OLLAMA_MODEL`, apoi rulează `python benchmark_runner.py --real-ollama`.
6. CI: workflow-ul nou rulează `mvn -q test` și `./gradlew testDebugUnitTest` pe versiunile de JDK cerute.
