# Ai Fitness Coach

Aplicație Android nativă Java, backend Spring Boot stratificat, JWT + OAuth 2.0 Google, Ollama local și RAG SQL peste baza alimentară furnizată.

## Arhitectură backend

- `controller/` — REST endpoints pentru auth, profil, planuri și health.
- `service/` + `service/impl/` — contracte și implementări pentru auth, profil, tokenuri și planuri.
- `repository/` — Spring Data JPA pentru utilizatori/profiluri/planuri și `SqliteFoodRepository` pentru RAG.
- `entity/` — entități persistate în H2: utilizator, profil și plan.
- `dto/` — request/response validate, separate de entități.

## Android activities

`LoginActivity`, `RegisterActivity`, `MainActivity` (dashboard), `ProfileActivity`, `PlanActivity` și `HistoryActivity`. JWT-ul se păstrează criptat cu Android Keystore. UI-ul folosește Material 3 Views, culori calme și liste de selecție, fără gradient.

## Pornire

Necesită JDK 21, Maven 3.9+, Android Studio/SDK 36 și Ollama.

1. Pornește Ollama: `ollama pull llama3.1`.
2. În `backend/`: `mvn spring-boot:run`. H2 persistă conturile, profilele și istoricul în `backend/data/coach`; baza alimentară este `backend/data/foods.sqlite`.
3. Deschide `android-app/` în Android Studio. Emulatorul folosește implicit `http://10.0.2.2:8080`. Pentru un telefon sau o tabletă din aceeași rețea, adaugă `fitness.apiBaseUrl=http://<IP-ul-PC-ului>:8080` în `android-app/local.properties` și rulează din nou aplicația din Android Studio.
4. Login local: creează cont în aplicație. Google OAuth2: setează `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` și configurează în Google Console redirect URI-ul backendului (`/login/oauth2/code/google`). La succes, backendul redirecționează un cod OAuth temporar la `aifitness://oauth2`; aplicația îl schimbă apoi pe JWT prin `POST /api/auth/exchange`.
5. Setează `JWT_SECRET` cu cel puțin 32 bytes înainte de utilizare în afara dezvoltării. Alte setări: `APP_DB_URL`, `APP_DB_USER`, `APP_DB_PASSWORD`, `FOODS_DB_PATH`, `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `SERVER_PORT`.

## Endpoints

- `POST /api/auth/register`, `POST /api/auth/login` — email/parolă și JWT.
- `GET/PUT /api/profile` — profilul utilizatorului autentificat.
- `POST /api/plans/generate`, `GET /api/plans` — generează și păstrează planuri.
- `GET /api/plans/latest` — cu tokenul Bearer al contului, întoarce `200` și același obiect JSON primit la generare sau în câmpul `plan` al jobului finalizat. Răspunsul este `204` fără corp dacă lipsesc planurile structurate, inclusiv pentru conturile care au doar rezumate vechi. Rezumatele rămân accesibile prin `GET /api/plans`.
- `GET /api/health` — verifică API și SQLite.
- `POST /api/workouts/generate` — generează și salvează două săptămâni de antrenamente pentru profilul contului autentificat. Cererea nu are corp. Răspunsul conține categoria IMC, nivelul de antrenament, stilul fiecărei săptămâni și cele șapte zile, inclusiv zilele de odihnă.
- `GET /api/workouts/latest` — întoarce programul contului pentru profilul curent sau `204` când trebuie generat unul. `GET /api/workouts/media/{id}/image` și `/gif` servesc ilustrația și animația originală cu token Bearer.
- Google OAuth2: `/oauth2/authorization/google`; JWT Bearer protejează endpointurile aplicației.

Setul de alimente are 7.792 rânduri. Retrievalul e SQL structurat după dietă și nutrienți, fără embeddings. Filtrarea lexicală nu certifică absența alergenilor; verifică etichetele produselor. IMC/caloriile și planurile sunt orientative, nu recomandări medicale.

## Ținte nutriționale și clasificare corporală

Profilul poate include greutatea-țintă, termenul, alergiile și răspunsurile de siguranță alimentară. Dacă este declarată sarcină/alăptare, afecțiune medicală, istoric de tulburare alimentară, IMC-țintă sub 18,5 sau ritm nerealist, generarea se oprește și cere sfatul unui specialist. Țintele sunt calculate în backend, nu de Ollama; răspunsul include macro-urile, avertismentele și verificările meniului.

În Acasă, analiza corporală oferă alegerea între „Măsurători cu ruleta · recomandat” și fotografia experimentală. Endpointul autentificat `POST /api/body-composition/navy` primește `waistCm`, `neckCm` și, pentru profilul feminin, `hipCm`. Ambele metode returnează o clasificare ACE conservatoare derivată din interval; aplicația nu afișează un procent punctual. Fotografia este trimisă temporar la Ollama-ul configurat și nu se salvează.

## Benchmark

Runnerul este `backend/benchmark_runner.py`. Din `backend/` rulează `python benchmark_runner.py`; acesta citește numai `benchmark_profiles.csv`, scenariile noi `benchmark_scenarios.csv` și SQLite în mod read-only. CSV-ul și rezumatul sunt scrise în `backend/data/benchmark_results/`. Implicit folosește un Ollama fals determinist, iar rezultatele sunt numai o verificare a runnerului, nu o măsură a unui model real. Pentru modelul local: setează `OLLAMA_BASE_URL` și `OLLAMA_MODEL`, apoi rulează `python benchmark_runner.py --real-ollama`.

Workflow-ul `.github/workflows/ci.yml` rulează backendul pe JDK 21 și testele Android pe JDK 17. Local, Android Studio folosește implicit emulatorul `http://10.0.2.2:8080`; pentru telefon pune `fitness.apiBaseUrl=http://<IP-ul-PC-ului>:8080` în propriul `android-app/local.properties`. HTTP este permis doar în varianta Android debug.

Benchmarkul sintetic cu 20 de profile din prezentare este în `backend/data/benchmark_profiles.csv`.

## Cameră

Analiza foto necesită un profil salvat și un model Ollama instalat care declară capabilitatea `vision`. Setează `OLLAMA_VISION_MODEL` la numele exact din `ollama list` și repornește backendul. Cu valoarea implicită goală, analiza este dezactivată.

După Confirm, telefonul verifică încadrarea înainte de a trimite fotografia. Endpointul autentificat `POST /api/body-composition/estimate` primește JPEG (maximum 5 MiB). Serverul procesează imaginea în memorie și o transmite instanței de la `OLLAMA_BASE_URL`. Un răspuns `422` cere refotografierea, iar `503` indică indisponibilitatea analizei. Rezultatul este experimental, necalibrat și prezentat ca interval de categorii ACE, nu ca procent punctual.

## Antrenamente

Din Acasă, alege „Generează antrenamentele”, apoi săptămâna, ziua și „Arată mai mult”. Profilul trebuie salvat înainte de prima generare. Schimbarea profilului cere un program nou.

Pornit din `backend/`, serviciul caută catalogul în `../exercises-dataset-main/exercises-dataset-main/`. Dacă îl muți, setează `EXERCISES_PATH` la directorul care conține `data/exercises.json`, `images/` și `videos/`. Generatorul folosește un subset de exerciții cu denumiri în română și media verificată. Instrucțiunile de execuție provin din câmpul englezesc al catalogului. Condițiile și atribuirea pentru media sunt în [NOTICE.md](exercises-dataset-main/exercises-dataset-main/NOTICE.md).

Dacă catalogul lipsește, backendul pornește în continuare. `GET /api/health` raportează `exerciseCatalog.available=false`, `exerciseCount=0` și un mesaj în română cu pașii de configurare. Generarea antrenamentelor răspunde cu `503` și un mesaj similar până când `EXERCISES_PATH` indică un catalog valid. Testele folosesc catalogul sintetic din `backend/src/test/resources/exercise-catalog-test/` și nu depind de imaginile sau arhiva datasetului real. Sursa și termenii datasetului instalat local sunt indicați în fișierul [NOTICE.md](exercises-dataset-main/exercises-dataset-main/NOTICE.md); un link de descărcare nu este documentat aici.

Ollama primește profilul pentru clasificare și alegerea stilurilor, apoi propune exerciții pentru zilele active. Backendul verifică pragurile IMC și propunerile în raport cu echipamentul și limitările. Pentru categoriile Supraponderal și Obezitate, un filtru de exerciții revizuit elimină mișcările cu încărcare mare pe genunchi. Catalogul local nu clasifică impactul fiecărei mișcări, așa că filtrul folosește ID-uri verificate. Când modelul local nu răspunde, generatorul folosește aceleași selecții permise pentru a construi programul. O limitare fizică pe care regulile nu o acoperă oprește generarea.
