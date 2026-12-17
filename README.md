# Miss Laura

Booking app for Miss Laura: an owner panel to manage the calendar, and a public booking page that clients open from a link (Instagram, WhatsApp).

Same stack and layout as Personal Finance v2.

| Part | Stack | Hosting |
| :--- | :--- | :--- |
| Frontend | React 19, Vite, TypeScript, Tailwind 4, React Router | Vercel |
| Backend | Spring Boot 4, Java 17, modular monolith with hexagonal layers | Contabo VPS (Docker) |
| Database | Postgres on Supabase, schema managed by Flyway (`booking` schema) | Supabase |
| Auth | Supabase Auth; the backend checks the tokens against the project's public keys | Supabase |

## Backend modules

```
identity  <-  catalog  <-  scheduling  <-  booking  <-  notifications
```

- `identity`: the signed-in owner, read from the Supabase token
- `catalog`: services (duration, price, deposit)
- `scheduling`: working hours, blocked times, availability engine
- `booking`: appointments, public booking flow
- `notifications`: confirmation and reminder emails
- `shared`: cross-cutting infrastructure, used by every module

Each module has `api / application / domain / infrastructure`. `ModuleArchitectureTest` (ArchUnit) enforces the dependency direction.

## Run locally (Docker only)

Only Docker is needed: Java, Maven and Node run inside containers.

1. Copy `apps/backend/.env.example` to `apps/backend/.env` and `apps/frontend/.env.example` to `apps/frontend/.env.local`, and fill in the Supabase values.
2. Start both apps:

```bash
docker compose up
```

The first start downloads the dependencies and takes a few minutes. After a Java change: `docker compose restart backend`.

Without Docker, with Java 17 and Node 22 installed: `./pf.sh` (Linux, macOS) or `pf.bat` (Windows).

- Frontend: http://localhost:5175 (owner panel), http://localhost:5175/book (public booking page)
- Backend: http://localhost:8081/swagger-ui.html

## Tests

```bash
cd apps/backend && ./mvnw test
```

```bash
cd apps/frontend && npm run lint && npm run build
```

## Secrets

Never commit `.env` files. The frontend only gets the Supabase anon key, which is public by design; the service_role key never leaves the server.
