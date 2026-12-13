# ApexDex - Instrucoes de Instanciacao

1. Configuracao (Opcional para IA Gemini):
   - Copiar backend/.env.example para backend/.env e definir GEMINI_API_KEY (se omitido, usa local_fallback offline com ML Kit OCR).

2. Docker Compose (Gateway :8080 + 5 Microsservicos):
   cd backend && docker compose up -d --build && docker compose ps

3. Popular Bases de Dados:
   cd backend && python seed.py
   - Contas de teste: diogo_gt / Password123! | sofia_riders / Password123! | tiago_touge / Password123!

4. App Android:
   - Emulador: http://10.0.2.2:8080
   - Dispositivo USB: adb -d reverse tcp:8080 tcp:8080
   - Abrir android/ no Android Studio e executar Run.
