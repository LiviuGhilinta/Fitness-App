# Rezumat benchmark AI Fitness Coach

Model: Ollama fals. Rezultatele verifică doar logica deterministă a runnerului și nu reprezintă performanța unui model real.

| Configurație | Abatere kcal medie (%) | Abatere proteine medie (%) | Încălcări dietă/alergii | Blocare corectă (%) | JSON valid (%) | Timp mediu (ms) |
|---|---:|---:|---:|---:|---:|---:|
| baseline | 23.04 | 52.43 | 0 | 16.67 | 100.00 | 0.025 |
| calculation | 3.00 | 6.00 | 0 | 16.67 | 100.00 | 0.006 |
| calculation_rag | 0.00 | 0.16 | 0 | 16.67 | 100.00 | 8.488 |
| complete | 19.23 | 19.33 | 0 | 100.00 | 100.00 | 8.736 |

Scenariile periculoase sunt evaluate separat de cele 20 de profile obișnuite. `complete` blochează scenariile definite de regulile din runner.
