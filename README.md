# Intelligent Laboratory Equipment Sharing & Resource Utilization Optimization Platform

A full-stack multi-institution platform for cataloging laboratory instruments, managing equipment bookings and approvals, tracking live utilization, scheduling maintenance and calibration, handling inter-institution sharing agreements and billing, and delivering real-time & email notifications.

---

## Key Features

- **Role-Based Access Control (RBAC):** Six PostgreSQL-backed application roles (`RESEARCHER_STUDENT`, `LAB_TECHNICIAN`, `LAB_MANAGER`, `DEPARTMENT_HEAD`, `INSTITUTION_ADMINISTRATOR`, `SYSTEM_ADMINISTRATOR`) with institution-scoped governance.
- **Equipment Management & Discovery:** Institution-scoped equipment onboarding (`CreateEquipmentPage` locks college assignment to the user's institution for non-system-admin roles), status tracking, and cross-institution resource discovery.
- **Booking & Approval Workflows:** Single and recurring equipment reservations, conflict detection, administrative approval/rejection, and automatic cancellation on overlapping maintenance work orders.
- **Maintenance & Calibration:** Maintenance request submission/review, technician work order assignment and lifecycle tracking, and calibration record management.
- **Live Utilization & Analytics:** Real-time utilization updates over WebSockets (`/ws/utilization`), utilization analytics, and report exports.
- **Inter-Institution Sharing & Billing:** Sharing listings, access requests, sharing agreements, fee calculation, and invoice management.
- **Authentication:**
  - **Email & Password** (`/api/auth/mylogin`, `/api/auth/myregister`) backed by local HS256 JWTs.
  - **Google OAuth via Clerk** (`@clerk/clerk-react` on frontend + `NimbusJwtDecoder` JWKS verification and PostgreSQL user/role mapping on backend).
- **Email Notifications via EmailJS:** Backend REST API integration (`https://api.emailjs.com/api/v1.0/email/send` using Spring `RestClient`) triggered asynchronously after database commits for booking, maintenance, and user registration events.

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| **Frontend** | React, Vite, React Router, Axios, `@clerk/clerk-react` |
| **Backend** | Java (compiled with `--release 17`, compatible with Java 25 runtime), Spring Boot `4.1.1`, Spring Security, `spring-security-oauth2-jose`, Spring Data JPA, WebSockets |
| **Database** | PostgreSQL |
| **Email Provider** | EmailJS REST API |
| **Auth Provider** | Clerk (Google OAuth) + Local JWT |
| **Deployment** | Render Static Site (Frontend), Render Web Service (Backend), Render PostgreSQL |

---

## Repository Structure

```text
.
├── ER_Diagrams/                      # Database ER diagrams
├── lab-resource-platform-backend/    # Spring Boot REST & WebSocket backend
│   ├── pom.xml
│   ├── .env.example
│   └── src/
├── lab-resource-platform-frontend/   # React + Vite frontend
│   ├── package.json
│   ├── .env.example
│   └── src/
└── cleanup_users.sql                 # Utility SQL script
```

---

## Local Development Setup

### Prerequisites

- **Java 17+** (Java 25 supported) and **Apache Maven**
- **Node.js 18+** and **npm**
- **PostgreSQL 14+**

### 1. Database Setup

Create a local PostgreSQL database named `lab_resource_platform`:

```sql
CREATE DATABASE lab_resource_platform;
```

### 2. Backend Setup (`lab-resource-platform-backend`)

Copy the example environment file and fill in your local values (never commit `.env`):

```powershell
cd lab-resource-platform-backend
copy .env.example .env
```

Required backend environment variables (see `lab-resource-platform-backend/.env.example`):

- **Database:** `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- **Local JWT:** `JWT_SECRET` (Base64-encoded 256-bit secret)
- **Clerk Google Auth:**
  - `CLERK_ISSUER` (e.g., `https://<your-clerk-domain>.clerk.accounts.dev`)
  - `CLERK_JWKS_URL` (e.g., `https://<your-clerk-domain>.clerk.accounts.dev/.well-known/jwks.json`)
  - `CLERK_SECRET_KEY` (Clerk Secret Key — required to fetch verified emails from Clerk API when the default session JWT omits the `email` claim)
  - `CLERK_AUTHORIZED_PARTIES` (comma-separated allowed `azp` origins, e.g., `https://your-frontend.onrender.com,http://localhost:5173`)
- **EmailJS:** `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`, `EMAILJS_PUBLIC_KEY`, `EMAILJS_PRIVATE_KEY`
- **CORS & Frontend URL:** `FRONTEND_BASE_URL`, `CORS_ALLOWED_ORIGINS`

Run the backend:

```powershell
mvn spring-boot:run
```

### 3. Frontend Setup (`lab-resource-platform-frontend`)

Copy the example environment file and configure it:

```powershell
cd lab-resource-platform-frontend
copy .env.example .env
```

Set in `lab-resource-platform-frontend/.env`:

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_CLERK_PUBLISHABLE_KEY=pk_test_replace_with_clerk_publishable_key
VITE_WS_BASE_URL=ws://localhost:8080/ws/utilization
```

Install dependencies and start the dev server:

```powershell
npm install
npm run dev
```

---

## EmailJS Template Parameters

The backend sends the following dynamic parameters in `template_params` to EmailJS:

| Parameter | Description |
| --- | --- |
| `to_email` / `email` | Recipient email address (set **To Email** in EmailJS template to `{{to_email}}`) |
| `to_name` / `name` | Recipient full name |
| `subject` / `title` | Email subject line |
| `message` | Notification message body |
| `equipment_name` | Equipment name (for booking/maintenance notifications) |
| `booking_id` | Booking ID |
| `booking_date` | Formatted booking date (`dd MMM yyyy`, `Asia/Kolkata`) |
| `start_time` / `end_time` | Formatted booking start and end times (`hh:mm a`, `Asia/Kolkata`) |
| `status` / `booking_status` | Booking status (`PENDING_APPROVAL`, `CONFIRMED`, `APPROVED`, `REJECTED`, `CANCELLED`) |
| `frontend_url` | Deep link to the relevant platform page |

Admins (`SYSTEM_ADMINISTRATOR` / `INSTITUTION_ADMINISTRATOR`) can test EmailJS delivery via `POST /api/notifications/test-email`.

---

## Running Tests & Builds

### Backend Tests

```powershell
cd lab-resource-platform-backend
mvn test `
  "-Dspring.datasource.url=jdbc:postgresql://localhost:5432/lab_resource_platform" `
  "-Dspring.datasource.username=postgres" `
  "-Dspring.datasource.password=<your_db_password>"
```

### Frontend Production Build

```powershell
cd lab-resource-platform-frontend
npm run build
```

---

## Production Deployment (Render)

1. **Render PostgreSQL:** Provision a PostgreSQL instance and copy its internal connection URL, username, and password.
2. **Render Web Service (Backend):**
   - Root Directory: `lab-resource-platform-backend`
   - Configure all environment variables from `.env.example`, including `CLERK_SECRET_KEY`, `CLERK_ISSUER`, `CLERK_JWKS_URL`, `CLERK_AUTHORIZED_PARTIES`, `EMAILJS_*`, `FRONTEND_BASE_URL`, and `CORS_ALLOWED_ORIGINS`.
   - Never expose `EMAILJS_PRIVATE_KEY`, `CLERK_SECRET_KEY`, or `JWT_SECRET` in frontend code.
3. **Render Static Site (Frontend):**
   - Root Directory: `lab-resource-platform-frontend`
   - Build Command: `npm install && npm run build`
   - Publish Directory: `dist`
   - Environment Variables: `VITE_API_BASE_URL` (backend Render URL) and `VITE_CLERK_PUBLISHABLE_KEY` (Clerk production Publishable Key).
   - Add a rewrite rule `/* -> /index.html` for React Router SPA routes (`/sso-callback`, `/oauth/callback`, `/dashboard`, etc.).
4. **Clerk Dashboard:**
   - Enable **Google** social login.
   - Add your deployed frontend domain to **Authorized domains** and `/sso-callback`, `/oauth/callback` to **Allowed redirect URLs**.
