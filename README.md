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

Necesită JDK 21, Maven 3.9+, Android Studio/SDK 35 și Ollama.

1. Pornește Ollama: `ollama pull llama3.1`.
2. În `backend/`: `mvn spring-boot:run`. H2 persistă conturile, profilele și istoricul în `backend/data/coach`; baza alimentară este `backend/data/foods.sqlite`.
3. Deschide `android-app/` în Android Studio. Emulatorul folosește `http://10.0.2.2:8080`; la telefon schimbă `ApiClient.BASE` cu adresa backendului.
4. Login local: creează cont în aplicație. Google OAuth2: setează `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` și configurează în Google Console redirect URI-ul backendului (`/login/oauth2/code/google`). Pentru un telefon/emulator, backendul trebuie accesibil la un host pe care Google îl acceptă ca redirect URI. La succes, backendul semnează JWT și redirecționează către `aifitness://oauth2`.
5. Setează `JWT_SECRET` cu cel puțin 32 bytes înainte de utilizare în afara dezvoltării. Alte setări: `APP_DB_URL`, `APP_DB_USER`, `APP_DB_PASSWORD`, `FOODS_DB_PATH`, `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `SERVER_PORT`.

## Endpoints

- `POST /api/auth/register`, `POST /api/auth/login` — email/parolă și JWT.
- `GET/PUT /api/profile` — profilul utilizatorului autentificat.
- `POST /api/plans/generate`, `GET /api/plans` — generează și păstrează planuri.
- `GET /api/health` — verifică API și SQLite.
- Google OAuth2: `/oauth2/authorization/google`; JWT Bearer protejează endpointurile aplicației.

Setul de alimente are 7.792 rânduri. Retrievalul e SQL structurat după dietă și nutrienți, fără embeddings. Filtrarea lexicală nu certifică absența alergenilor; verifică etichetele produselor. IMC/caloriile și planurile sunt orientative, nu recomandări medicale.

Benchmarkul sintetic cu 20 de profile din prezentare este în `backend/data/benchmark_profiles.csv`.
