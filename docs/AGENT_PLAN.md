# Plan de lucru pentru continuarea AI Fitness Coach

## Verificare inițială

Revizuirea inițială a confirmat problemele din catalog, țintele nutriționale, datele body-fat, transferul OAuth și lipsa benchmarkului. Implementarea inițială a catalogului, OAuth și securității a fost preluată din starea proiectului; am completat țintele nutriționale, clasificarea Navy/ACE, UI-ul Android și runnerul de benchmark.

## Ordinea de lucru

1. Catalogul de exerciții: diagnostic fără I/O la pornire, stare catalog în `/api/health`, răspuns API localizat când catalogul lipsește, catalog sintetic pentru teste și instrucțiuni README bazate pe NOTICE.
2. Nutriție: profil compatibil cu câmpuri noi opționale, serviciu pur pentru ținte, limite și macro, blocări de siguranță, selecție/scalare meniuri după kcal și proteine, validator cu probleme structurate și UI minim pentru ținte și avertismente.
3. Body-fat: înlocuirea prezentării procentului unic cu un interval și clasificare ACE conservatoare. Dacă intervalul intersectează clase multiple, afișarea ambiguității. Păstrarea datelor istorice și a contractului unde este posibil, plus metoda Navy pe ruletă, validare, confidențialitate și teste.
4. Benchmark: citire CSV nemodificat, scenarii negative separate, Ollama fals implicit și opțiune pentru Ollama local; rulare numai read-only față de SQLite.
5. Securitate: schimb OAuth prin cod temporar de unică folosință, validare secret JWT în profilul prod, trafic HTTP permis doar în debug și verificări de securitate existente.
6. Reformatare doar după stabilizarea logicii și testele verzi.
7. Teste, CI, hash SHA-256 al `coach.mv.db` înainte/după și raport final. RAG hybrid este în afara scopului până când sarcinile 1–7 sunt terminate și verificate.

## Constrângeri

- Nu rulez comenzi Git și nu editez `.gitignore`.
- Nu modific fișierele existente protejate din `backend/data/`; promptul solicită fișiere noi pentru scenarii și rezultate de benchmark.
- Endpointurile existente rămân compatibile, iar câmpurile DTO noi se adaugă.
- Testele folosesc baze temporare și nu ating H2 persistent.
- Nu afirm că builduri, teste, benchmark ori verificări vizuale au reușit fără rulare efectivă.
- Avertismentul „nu este sfat medical” rămâne vizibil. Limitele numerice primesc surse în comentarii.

## Rezultat al verificării

- Backend: `mvn -q test` a trecut (15 teste, 0 eșecuri) pe JDK 27 disponibil local; JDK 21 nu este instalat pentru o validare identică CI.
- Android: `testDebugUnitTest assembleDebug` a trecut. APK-ul folosește manifestul debug pentru HTTP și default `10.0.2.2`; local.properties-ul existent nu a fost modificat.
- Benchmark fals: 26 profile/scenarii × 4 configurații (104 rânduri), etichetat explicit ca rezultat determinist, nu model real.
- SHA-256 pentru `backend/data/coach.mv.db` a rămas identic înainte/după.
- Reformatarea completă a fișierelor dense și rularea workflow-ului GitHub CI rămân de făcut/verificat; RAG semantic este omis conform ordinii condiționale.
