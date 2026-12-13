# ApexDex - Instrucoes de Instanciacao

1. Docker Compose (Gateway :8080 + 5 Microsservicos):
   cd backend && docker compose up -d --build && docker compose ps

2. Popular Bases de Dados:
   cd backend && python seed.py

3. App Android:
   - Emulador: http://10.0.2.2:8080
   - Dispositivo USB: adb -d reverse tcp:8080 tcp:8080
   - Abrir android/ no Android Studio e executar Run.
