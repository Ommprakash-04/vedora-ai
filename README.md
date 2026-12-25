# VIDORA AI

**Create. Imagine. Animate.**

VIDORA AI is a production-oriented AI video creation platform enabling creators to generate videos from text prompts and uploaded images, with real-time progress streaming, isolated FFmpeg mastering, private Supabase Storage, and administrator-managed free-tier quotas.

---

## Technology Stack

- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS, Framer Motion, React Router, Supabase JS Auth
- **Backend**: Java 21, Spring Boot 3.4, Maven, Spring Security (Supabase JWT verification + RBAC), Spring Data JPA, WebFlux, SSE
- **Media Worker**: Isolated Java 21 Spring Boot + FFmpeg/FFprobe container (`worker/`)
- **Database & Storage**: Supabase PostgreSQL (with Row Level Security) & Private Supabase Storage (`vidora-assets`)
- **AI Integration**: Pluggable `VideoGenerationProvider` adapters (`Replicate`, `Runway ML`, `fal.ai`, self-hosted open-source HTTP gateway, and dev-only FFmpeg Demo renderer)
- **Deployment**: Docker & Docker Compose

---

## Repository Structure

```text
VIDORA AI/
├── frontend/               # React + TypeScript + Vite + Tailwind UI
├── backend/                # Java 21 Spring Boot API & async generation engine
├── worker/                 # Isolated Java 21 FFmpeg media processing service
├── database/migrations/    # Version-controlled Supabase SQL migrations & RLS
├── docker/                 # Dockerfiles, nginx.conf, docker-compose.yml
├── docs/                   # Architecture, Database, API, Security, Deployment & Troubleshooting docs
└── .env.example            # Environment variable template (no secrets)
```

---

## Quick Start (Local Development)

### 1. Configure Environment Variables
Copy `.env.example` to `.env` (and optionally `frontend/.env`, `backend/.env`, `worker/.env`) and populate your Supabase credentials and at least one AI video provider token.

### 2. Apply Supabase SQL Migrations
Run the SQL files in `database/migrations/` sequentially in the Supabase SQL Editor (see [docs/DATABASE.md](docs/DATABASE.md)):
1. `001_initial_schema.sql`
2. `002_rls_policies.sql`
3. `003_functions_triggers.sql`
4. `004_seed_defaults.sql`

### 3. Run the FFmpeg Worker (Optional locally if `ffmpeg` is on PATH)
```bash
cd worker
mvn spring-boot:run
```

### 4. Run the Java 21 Spring Boot Backend
```bash
cd backend
mvn spring-boot:run
```
Backend starts on `http://localhost:8080` (`dev` profile uses H2 in-memory DB if `DATABASE_URL` is omitted, or connects to Supabase PostgreSQL when configured).

### 5. Run the React Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`.

---

## Running Automated Tests

```bash
# Backend integration & failure-recovery tests
cd backend && mvn test

# FFmpeg worker security & health tests
cd worker && mvn test

# Frontend unit & guard tests + production build
cd frontend && npm test && npm run build
```

---

## Documentation Index

- [Architecture Guide](docs/ARCHITECTURE.md)
- [Database Schema & Supabase Setup](docs/DATABASE.md)
- [REST API Specification](docs/API.md)
- [Docker & Production Deployment](docs/DEPLOYMENT.md)
- [Security Checklist](docs/SECURITY.md)
- [Troubleshooting Guide](docs/TROUBLESHOOTING.md)
- [Build Progress](docs/PROGRESS.md)
